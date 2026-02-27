package co.peerless.seabaas.services;

import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.ChargeValue;
import co.peerless.seabaas.dto.request.ChargeApplicableTaxDto;
import co.peerless.seabaas.dto.request.ChargeApplicableTaxWrapperDto;
import co.peerless.seabaas.dto.request.ChargeRequestDto;
import co.peerless.seabaas.dto.request.ImpactedLedgerDto;
import co.peerless.seabaas.dto.response.ChargeResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.ChargeApplicableTaxModel;
import co.peerless.seabaas.model.lms.ChargeImpactedLedgerModel;
import co.peerless.seabaas.model.lms.ChargeModel;
import co.peerless.seabaas.model.lms.ChargeValueModel;
import co.peerless.seabaas.repository.lms.ChargeApplicableTaxRepository;
import co.peerless.seabaas.repository.lms.ChargeImpactedLedgerRepository;
import co.peerless.seabaas.repository.lms.ChargeModelRepository;
import co.peerless.seabaas.repository.lms.ChargeValueRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.getCurrentUserProfile;

/**
 * Service class responsible for handling business logic related to charges in the system.
 * <p>
 * This service encapsulates operations related to charges, such as calculating, applying, and managing charges
 * for various transactions e.g. disbursement, interest repayment, principal repayments etc.
 * </p>
 **/
@Service
@Slf4j
public class ChargeService {

    private final ChargeModelRepository chargeModelRepository;
    private final ChargeValueRepository chargeValueRepository;
    private final ChargeApplicableTaxRepository chargeApplicableTaxRepository;
    private final ChargeImpactedLedgerRepository chargeImpactedLedgerRepository;
    private final ObjectMapper objectMapper;
//    @Autowired
//    private LoggerUtil log;

    @Autowired
    public ChargeService(final ChargeModelRepository chargeModelRepository,
                         final ChargeApplicableTaxRepository chargeApplicableTaxRepository,
                         final ObjectMapper objectMapper, final ChargeValueRepository chargeValueRepository,
                         final ChargeImpactedLedgerRepository chargeImpactedLedgerRepository) {
        this.chargeModelRepository = chargeModelRepository;
        this.objectMapper = objectMapper;
        this.chargeValueRepository = chargeValueRepository;
        this.chargeImpactedLedgerRepository = chargeImpactedLedgerRepository;
        this.chargeApplicableTaxRepository = chargeApplicableTaxRepository;
    }

    @Transactional
    public List<ChargeResponseDto> createChargesInBulkByLoanId(List<ChargeRequestDto> chargeRequestList,
                                                               UUID loanRequestId, Boolean isRequest, AccountEventEnum accountEventEnum) {
        List<ChargeResponseDto> chargeResponseDtoList = new ArrayList<>();
        UserProfileDto userProfile = getCurrentUserProfile();
        for (ChargeRequestDto chargeRequestDto : chargeRequestList) {
            try {
                log.info("ChargeService | createCharge  | request to create a charge | payload {}", objectMapper.writeValueAsString(chargeRequestDto));

                UUID loanId = isRequest ? null : loanRequestId;
                ChargeModel chargeModel = ChargeModel.builder()
                        .name(chargeRequestDto.getName())
                        .accountingEvent(accountEventEnum)
                        .currency(chargeRequestDto.getCurrency())
                        .currencyId(chargeRequestDto.getCurrencyId())
                        .description(chargeRequestDto.getDescription())
                        .createdBy(userProfile.getUsername())
                        .createdById(userProfile.getId())
                        .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                        .loanRequestId(isRequest ? loanRequestId : null)
                        .loanId(loanId)
                        .build();

                ChargeModel savedChargeModel = chargeModelRepository.save(chargeModel);
                UUID chargeId = savedChargeModel.getChargeId();
                Collection<ChargeValueModel> savedChargeValues = createChargeValue(chargeId, chargeRequestDto);
                List<ChargeApplicableTaxModel> savedChargeApplicableTaxes = createTax(savedChargeModel, chargeRequestDto.getChargeApplicableTaxArray());
                List<ChargeImpactedLedgerModel> savedImpactedLedgers = createImpactedLedgers(savedChargeModel, chargeRequestDto.getImpactedLedgers());

                ChargeResponseDto chargeResponseDto = getChargeResponseDto(savedChargeModel, savedChargeValues, chargeId,
                        savedChargeApplicableTaxes, savedImpactedLedgers);
                chargeResponseDtoList.add(chargeResponseDto);
            } catch (Exception exception) {
                log.error("ChargeService | createCharge  | error creating charge: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred creating a charge: " + exception.getLocalizedMessage());
            }
        }
        if (!chargeResponseDtoList.isEmpty()) {
            log.info("ChargeService | createChargeValue  | Charge created successfully");
        }
        return chargeResponseDtoList;
    }

    @Transactional
    public ResponseBodyWrapperDto<ChargeResponseDto> getChargeByChargeId(UUID chargeId) {
        Optional<ChargeModel> chargeModelOptional = chargeModelRepository.findByChargeId(chargeId);
        if (chargeModelOptional.isPresent()) {
            try {
                log.info("ChargeService | getChargeByChargeId  | request to fetch charge id {}", chargeId);
                List<ChargeValueModel> chargeValueModels = chargeValueRepository.findAllByChargeId(chargeId);
                List<ChargeApplicableTaxModel> chargeApplicableTaxes = chargeApplicableTaxRepository.findAllByChargeId(chargeId);
                List<ChargeImpactedLedgerModel> impactedLedgers = chargeImpactedLedgerRepository.findAllByChargeId(chargeId);

                ChargeResponseDto chargeResponseDto = getChargeResponseDto(chargeModelOptional.get(), chargeValueModels, chargeId,
                        chargeApplicableTaxes, impactedLedgers);

                log.info("ChargeService | getChargeByChargeId  | Charge fetched successfully");
                return new ResponseBodyWrapperDto<>(
                        ResponseStatusDto.builder()
                                .statusCode(String.valueOf(HttpStatus.OK.value()))
                                .statusDesc("Charge fetched successfully")
                                .build(),
                        chargeResponseDto
                );
            } catch (Exception exception) {
                log.error("ChargeService | getChargeByChargeId  | error fetching charge: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred fetching charge: " + exception.getLocalizedMessage());
            }
        } else {
            throw new NotFoundException(String.format("Charge with chargeId %s not found", chargeId));
        }
    }

    public List<ChargeResponseDto> getAllChargesByLoanIdOrRequestId(UUID loanId) {

        List<ChargeModel> chargeModelList;
        List<ChargeResponseDto> loanChargesList = new ArrayList<>();
        String recordType = "loan request";
        chargeModelList = chargeModelRepository.findAllByLoanRequestId(loanId);

        if (chargeModelList == null || chargeModelList.isEmpty()){
            recordType = "loan";
            chargeModelList = chargeModelRepository.findAllByLoanId(loanId);
        }

        try {
            log.info("ChargeService | getAllChargesByLoanIdOrRequestId  | request to fetch all charges applied to {} : Id {}", recordType, loanId);

            for (ChargeModel chargeModel : chargeModelList) {
                UUID chargeId = chargeModel.getChargeId();
                List<ChargeValueModel> chargeValueModels = chargeValueRepository.findAllByChargeId(chargeId);
                List<ChargeApplicableTaxModel> chargeApplicableTaxes = chargeApplicableTaxRepository.findAllByChargeId(chargeId);
                List<ChargeImpactedLedgerModel> impactedLedgers = chargeImpactedLedgerRepository.findAllByChargeId(chargeId);

                ChargeResponseDto chargeResponseDto = getChargeResponseDto(chargeModel, chargeValueModels, chargeId,
                        chargeApplicableTaxes, impactedLedgers);
                loanChargesList.add(chargeResponseDto);
            }

            log.info("ChargeService | getAllChargesByLoanIdOrRequestId  | Charges fetched successfully");
            return loanChargesList;
        } catch (Exception exception) {
            log.error("ChargeService | getAllChargesByLoanIdOrRequestId  | error fetching charges for : {} Id : {} : Error {}", recordType, loanId, exception.getLocalizedMessage());
            throw new InternalErrorException(String.format("Error occurred fetching charges for : %s Id : %s : Error %s ", recordType, loanId, exception.getLocalizedMessage()));
        }
    }

    @Transactional(Transactional.TxType.REQUIRED)
    @SneakyThrows
    public Collection<ChargeValueModel> createChargeValue(UUID chargeId, ChargeRequestDto chargeRequestDto) {
        Optional<ChargeModel> chargeOptional = chargeModelRepository.findById(chargeId);
        UserProfileDto userProfile = getCurrentUserProfile();

        if (chargeOptional.isPresent()) {

            log.info("ChargeService | createChargeValue  | request to create a charge value | payload {}", objectMapper.writeValueAsString(chargeRequestDto));
            try {
                Collection<ChargeValueModel> chargeValueModels = new HashSet<>();
                for (ChargeValue chargeValue : chargeRequestDto.getChargeValue()) {
                    ChargeValueModel chargeValueModel = ChargeValueModel.builder()
                            .charge_type(chargeValue.getCharge_type())
                            .charge_amount(chargeValue.getCharge_amount())
                            .charge_interval(chargeValue.isCharge_interval())
                            .charge_amount_type(chargeValue.getCharge_amount_type())
                            .charge_interval_value(chargeValue.getCharge_interval_value())
                            .compare_charge_parameter(chargeValue.getCompare_charge_parameter())
                            .minimum_transaction_value(chargeValue.getMinimum_transaction_value())
                            .maximum_transaction_value(chargeValue.getMaximum_transaction_value())
                            .compare_charge_percentage_value(chargeValue.getCompare_charge_percentage_value())
                            .compare_charge_currency_value(chargeValue.getCompare_charge_currency_value())
                            .chargeId(chargeId)
                            .createdBy(userProfile.getUsername())
                            .createdById(userProfile.getId())
                            .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                            .build();

                    chargeValueModels.add(chargeValueModel);
                }
                if (!chargeValueModels.isEmpty()) {
                    log.info("ChargeService | createChargeValue  | Charge value created successfully");
                    return chargeValueRepository.saveAll(chargeValueModels);
                }
                return chargeValueRepository.findAllByChargeId(chargeId);
            } catch (Exception exception) {
                log.error("ChargeService | createChargeValue  | error creating charge value: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred creating a charge value: " + exception.getLocalizedMessage());
            }
        } else {
            throw new NotFoundException(String.format("Charge with the chargeId %s not found", chargeId));
        }
    }

    @Transactional(Transactional.TxType.REQUIRED)
    public List<ChargeApplicableTaxModel> createTax(ChargeModel savedChargeModel,
                                                    List<ChargeApplicableTaxWrapperDto> applicableTaxList) {

        UUID chargeId = savedChargeModel.getChargeId();
        List<ChargeApplicableTaxModel> chargeApplicableTaxModels = null;
        UserProfileDto userProfile = getCurrentUserProfile();

        if (chargeId != null && applicableTaxList != null && !applicableTaxList.isEmpty()) {
            try {
                log.info("ChargeService | createTax  | request to create tax | payload {}", applicableTaxList);

                Collection<ChargeApplicableTaxModel> modelCollection = new HashSet<>();

                for (ChargeApplicableTaxWrapperDto wrapper : applicableTaxList) {

                    List<ChargeApplicableTaxDto> taxes = wrapper.getChargeApplicableTaxes();
                    if (taxes == null || taxes.isEmpty()) {
                        continue;
                    }

                    for (ChargeApplicableTaxDto taxDto : taxes) {
                        if (taxDto.getTaxId() == null || taxDto.getTaxName() == null) {
                            throw new InternalErrorException(
                                    "Invalid tax configuration: tax_id and tax_name must not be null");
                        }

                        ChargeApplicableTaxModel taxModel = ChargeApplicableTaxModel.builder()
                                .taxId(taxDto.getTaxId())
                                .taxName(taxDto.getTaxName())
                                .createdBy(userProfile.getUsername())
                                .createdById(userProfile.getId())
                                .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                                .chargeId(chargeId)
                                .build();

                        modelCollection.add(taxModel);
                    }
                }

                if (!modelCollection.isEmpty()) {
                    chargeApplicableTaxModels = chargeApplicableTaxRepository.saveAll(modelCollection);
                    log.info("ChargeService | createTax  | Tax value(s) created successfully");
                }
            } catch (Exception exception) {
                log.error("ChargeService | createTax  | error creating tax value: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred creating a tax value: " + exception.getLocalizedMessage());
            }
        }

        return chargeApplicableTaxModels;
    }


    @Transactional(Transactional.TxType.REQUIRED)
    public List<ChargeImpactedLedgerModel> createImpactedLedgers(ChargeModel chargeModel, List<ImpactedLedgerDto> impactedLedgerList) {
        List<ChargeImpactedLedgerModel> chargeImpactedLedgerModels = null;
        UserProfileDto userProfile = getCurrentUserProfile();
        if (chargeModel != null && impactedLedgerList != null) {
            try {
                log.info("ChargeService | createImpactedLedgers  | request to create impacted ledgers | payload {}", objectMapper.writeValueAsString(impactedLedgerList));

                Collection<ChargeImpactedLedgerModel> chargeImpactedLedgerModelCollection = new HashSet<>();
                for (ImpactedLedgerDto impactedLedger : impactedLedgerList) {
                    ChargeImpactedLedgerModel chargeImpactedLedgerModel = ChargeImpactedLedgerModel.builder()
                            .ledgerId(impactedLedger.getLedgerId())
                            .ledgerName(impactedLedger.getLedgerName())
                            .ledgerCode(impactedLedger.getLedgerCode())
                            .balanceImpact(impactedLedger.getBalanceImpact())
                            .allocation(impactedLedger.getAllocation())
                            .glClass(impactedLedger.getGlClass())
                            .createdBy(userProfile.getUsername())
                            .createdById(userProfile.getId())
                            .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                            .chargeId(chargeModel.getChargeId())
                            .build();
                    chargeImpactedLedgerModelCollection.add(chargeImpactedLedgerModel);
                }

                chargeImpactedLedgerModels = chargeImpactedLedgerRepository.saveAll(chargeImpactedLedgerModelCollection);
                log.info("ChargeService | createImpactedLedgers  | Impacted Ledgers created successfully");

                return chargeImpactedLedgerModels;
            } catch (Exception exception) {
                log.error("ChargeService | createImpactedLedgers  | error creating impacted ledgers : {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred creating impacted ledgers: " + exception.getLocalizedMessage());
            }
        }
        return chargeImpactedLedgerModels;
    }

    @Transactional
    public ResponseBodyWrapperDto updateChargeByChargeId(UUID chargeId, ChargeRequestDto chargeRequestDto, AccountEventEnum accountEventEnum) {

        Optional<ChargeModel> chargeModelOptional = chargeModelRepository.findByChargeId(chargeId);
        UserProfileDto userProfile = getCurrentUserProfile();
        if (chargeModelOptional.isPresent()) {
            try {
                log.info("ChargeService | updateChargeByChargeId  | request to update charge | payload {}", objectMapper.writeValueAsString(chargeRequestDto));

                ChargeModel existingChargeModel = chargeModelOptional.get();

                existingChargeModel.setName(chargeRequestDto.getName());
                existingChargeModel.setCurrency(chargeRequestDto.getCurrency());
                existingChargeModel.setAccountingEvent(accountEventEnum);
                existingChargeModel.setCurrencyId(chargeRequestDto.getCurrencyId());
                existingChargeModel.setDescription(chargeRequestDto.getDescription());
                existingChargeModel.setLastModifiedBy(userProfile.getUsername());
                existingChargeModel.setLastModifiedById(userProfile.getId());
                existingChargeModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                ChargeModel updatedChargeModel = chargeModelRepository.save(existingChargeModel);


                Collection<ChargeValueModel> updatedChargeValues = updateChargeValueByChargeId(chargeId, chargeRequestDto);
                List<ChargeApplicableTaxModel> updatedChargeApplicableTaxes = updateTaxByChargeId(chargeId, chargeRequestDto.getChargeApplicableTaxArray());
                List<ChargeImpactedLedgerModel> updatedImpactedLedgers = updateImpactedLedgersByChargeId(chargeId, chargeRequestDto.getImpactedLedgers());

                ChargeResponseDto chargeResponseDto = getChargeResponseDto(updatedChargeModel, updatedChargeValues, chargeId,
                        updatedChargeApplicableTaxes, updatedImpactedLedgers);

                log.info("ChargeService | updateChargeByChargeId  | Charge updated successfully");
                return new ResponseBodyWrapperDto<>(
                        ResponseStatusDto.builder()
                                .statusCode(String.valueOf(HttpStatus.OK.value()))
                                .statusDesc("Charge updated successfully")
                                .build(),
                        chargeResponseDto
                );
            } catch (Exception exception) {
                log.error("ChargeService | updateChargeByChargeId  | error updating charge: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred updating charge: " + exception.getLocalizedMessage());
            }
        } else {
            throw new NotFoundException(String.format("Charge with chargeId %s not found", chargeId));
        }
    }

    @Transactional
    public List<ChargeResponseDto> updateChargesInBulkByLoanId(List<ChargeRequestDto> chargeRequestList,
                                                               UUID loanRequestId, Boolean isRequest, AccountEventEnum accountEventEnum) {

        List<ChargeModel> existingCharges = isRequest ? chargeModelRepository.findAllByLoanRequestId(loanRequestId) : chargeModelRepository.findAllByLoanId(loanRequestId);
        String recordType = isRequest ? "loan request" : "loan";
        List<ChargeResponseDto> chargeResponseDtoList;
        if (existingCharges != null && !existingCharges.isEmpty()) {
            for (ChargeModel existingChargeModel : existingCharges) {
                chargeApplicableTaxRepository.markAsDeletedAllByChargeId(existingChargeModel.getChargeId());
                chargeImpactedLedgerRepository.markAsDeletedAllByChargeId(existingChargeModel.getChargeId());
                chargeValueRepository.markAsDeletedAllByChargeId(existingChargeModel.getChargeId());
                chargeModelRepository.deleteById(existingChargeModel.getChargeId());
            }
        }

        chargeResponseDtoList = createChargesInBulkByLoanId(chargeRequestList, loanRequestId, isRequest, accountEventEnum);
        log.info("ChargeService | updateChargesInBulkByLoanId | charges update for {} Id {} executed successfully", recordType, loanRequestId);
        return chargeResponseDtoList;
    }

    @Transactional
    public Collection<ChargeValueModel> updateChargeValueByChargeId(UUID chargeId, ChargeRequestDto chargeRequestDto) {

        List<ChargeValueModel> existingChargeValueModels = chargeValueRepository.findAllByChargeId(chargeId);
        UserProfileDto userProfile = getCurrentUserProfile();

        try {
            log.info("ChargeService | updateChargeValueByChargeId  | request to update charge value | payload {}", objectMapper.writeValueAsString(chargeRequestDto));

            if (chargeRequestDto.getChargeValue() != null) {
                if (existingChargeValueModels != null) {
                    existingChargeValueModels.forEach(chargeValueModel ->
                            chargeValueRepository.markAsDeletedByChargeValueIdAndChargeId(chargeValueModel.getChargeValueId(), chargeId));
                }

                Collection<ChargeValueModel> chargeValueModels = new HashSet<>();
                for (ChargeValue chargeValue : chargeRequestDto.getChargeValue()) {
                    ChargeValueModel chargeValueModel = ChargeValueModel.builder()
                            .charge_type(chargeValue.getCharge_type())
                            .charge_amount(chargeValue.getCharge_amount())
                            .charge_interval(chargeValue.isCharge_interval())
                            .charge_amount_type(chargeValue.getCharge_amount_type())
                            .charge_interval_value(chargeValue.getCharge_interval_value())
                            .compare_charge_parameter(chargeValue.getCompare_charge_parameter())
                            .minimum_transaction_value(chargeValue.getMinimum_transaction_value())
                            .maximum_transaction_value(chargeValue.getMaximum_transaction_value())
                            .compare_charge_percentage_value(chargeValue.getCompare_charge_percentage_value())
                            .compare_charge_currency_value(chargeValue.getCompare_charge_currency_value())
                            .chargeId(chargeId)
                            .createdBy(userProfile.getUsername())
                            .createdById(userProfile.getId())
                            .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                            .build();
                    chargeValueModels.add(chargeValueModel);
                }
                if (!chargeValueModels.isEmpty()) {
                    chargeValueRepository.saveAll(chargeValueModels);
                }
            }
            log.info("ChargeService | updateChargeValueByChargeId  | Charge value updated successfully");
            return chargeValueRepository.findAllByChargeId(chargeId);
        } catch (Exception exception) {
            log.error("ChargeService | updateChargeValueByChargeId  | error updating charge value: {}", exception.getLocalizedMessage());
            throw new InternalErrorException("Error occurred updating a charge value: " + exception.getLocalizedMessage());
        }
    }

    @Transactional
    public List<ChargeApplicableTaxModel> updateTaxByChargeId(
            UUID chargeId,
            List<ChargeApplicableTaxWrapperDto> chargeApplicableTaxDtoList) {

        List<ChargeApplicableTaxModel> existingTaxModels =
                chargeApplicableTaxRepository.findAllByChargeId(chargeId);
        UserProfileDto userProfile = getCurrentUserProfile();

        try {
            log.info("ChargeService | updateTaxByChargeId  | request to update tax | payload {}",
                    objectMapper.writeValueAsString(chargeApplicableTaxDtoList));

            // If request sent null => clear all taxes
            if (chargeApplicableTaxDtoList == null) {
                if (existingTaxModels != null && !existingTaxModels.isEmpty()) {
                    List<UUID> droppedTaxIds = existingTaxModels.stream()
                            .map(ChargeApplicableTaxModel::getTaxId)
                            .collect(Collectors.toList());

                    for (UUID taxId : droppedTaxIds) {
                        chargeApplicableTaxRepository.markAsDeletedByTaxIdAndChargeId(taxId, chargeId);
                    }
                }

                log.info("ChargeService | updateTaxByChargeId  | Tax value updated successfully (all removed)");
                return chargeApplicableTaxRepository.findAllByChargeId(chargeId);
            }

            // Flatten requested taxes from wrappers
            List<ChargeApplicableTaxDto> requestedTaxes = new ArrayList<>();
            for (ChargeApplicableTaxWrapperDto wrapper : chargeApplicableTaxDtoList) {
                if (wrapper.getChargeApplicableTaxes() != null) {
                    requestedTaxes.addAll(wrapper.getChargeApplicableTaxes());
                }
            }

            // If there were no taxes in the payload, treat as clear-all as well
            if (requestedTaxes.isEmpty()) {
                if (existingTaxModels != null && !existingTaxModels.isEmpty()) {
                    List<UUID> droppedTaxIds = existingTaxModels.stream()
                            .map(ChargeApplicableTaxModel::getTaxId)
                            .collect(Collectors.toList());

                    for (UUID taxId : droppedTaxIds) {
                        chargeApplicableTaxRepository.markAsDeletedByTaxIdAndChargeId(taxId, chargeId);
                    }
                }

                log.info("ChargeService | updateTaxByChargeId  | Tax value updated successfully (no requested taxes)");
                return chargeApplicableTaxRepository.findAllByChargeId(chargeId);
            }

            // Extract existing + requested IDs
            List<UUID> existingTaxIds = existingTaxModels == null
                    ? new ArrayList<>()
                    : existingTaxModels.stream()
                    .map(ChargeApplicableTaxModel::getTaxId)
                    .toList();

            List<UUID> requestedTaxIds = requestedTaxes.stream()
                    .map(ChargeApplicableTaxDto::getTaxId)
                    .toList();

            // ---- Newly added taxes ----
            List<UUID> newTaxIds = new ArrayList<>(requestedTaxIds);
            newTaxIds.removeAll(existingTaxIds);

            if (!newTaxIds.isEmpty()) {
                List<ChargeApplicableTaxDto> newTaxes = requestedTaxes.stream()
                        .filter(tax -> newTaxIds.contains(tax.getTaxId()))
                        .toList();

                for (ChargeApplicableTaxDto taxDto : newTaxes) {
                    if (taxDto.getTaxId() == null || taxDto.getTaxName() == null) {
                        throw new InternalErrorException(
                                "Invalid tax configuration: tax_id and tax_name must not be null");
                    }

                    ChargeApplicableTaxModel taxModel = ChargeApplicableTaxModel.builder()
                            .taxId(taxDto.getTaxId())
                            .taxName(taxDto.getTaxName())
                            .createdBy(userProfile.getUsername())
                            .createdById(userProfile.getId())
                            .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                            .chargeId(chargeId)
                            .build();

                    chargeApplicableTaxRepository.save(taxModel);
                }
            }

            // ---- Dropped / removed taxes ----
            List<UUID> droppedTaxIds = new ArrayList<>(existingTaxIds);
            droppedTaxIds.removeAll(requestedTaxIds);

            if (!droppedTaxIds.isEmpty()) {
                for (UUID taxId : droppedTaxIds) {
                    chargeApplicableTaxRepository.markAsDeletedByTaxIdAndChargeId(taxId, chargeId);
                }
            }

            log.info("ChargeService | updateTaxByChargeId  | Tax value updated successfully");
            return chargeApplicableTaxRepository.findAllByChargeId(chargeId);

        } catch (Exception exception) {
            log.error("ChargeService | updateTaxByChargeId  | error updating tax value: {}",
                    exception.getLocalizedMessage());
            throw new InternalErrorException(
                    "Error occurred updating a tax value: " + exception.getLocalizedMessage());
        }
    }


    @Transactional
    public List<ChargeImpactedLedgerModel> updateImpactedLedgersByChargeId(UUID chargeId, List<ImpactedLedgerDto> impactedLedgerDtoList) {

        List<ChargeImpactedLedgerModel> chargeImpactedLedgerList = chargeImpactedLedgerRepository.findAllByChargeId(chargeId);
        UserProfileDto userProfile = getCurrentUserProfile();

        try {
            log.info("ChargeService | updateImpactedLedgersByChargeId  | request to update impacted ledgers | payload {}", objectMapper.writeValueAsString(impactedLedgerDtoList));
            List<UUID> impactedLedgerRequest;
            List<UUID> droppedLedgerIds;
            List<UUID> newAddedImpactedLedgerIds;
            if (impactedLedgerDtoList == null) {
                if (chargeImpactedLedgerList != null) {
                    droppedLedgerIds = chargeImpactedLedgerList.stream()
                            .map(ChargeImpactedLedgerModel::getLedgerId)
                            .collect(Collectors.toList());
                    if (!droppedLedgerIds.isEmpty()) {
                        for (UUID ledgerId : droppedLedgerIds) {
                            chargeImpactedLedgerRepository.markAsDeletedByLedgerIdAndChargeId(ledgerId, chargeId);
                        }
                    }
                }
            } else {
                if (chargeImpactedLedgerList == null) {
                    // Persist the impacted Ledgers array into DB.
                    for (ImpactedLedgerDto impactedLedger : impactedLedgerDtoList) {
                        ChargeImpactedLedgerModel chargeImpactedLedgerModel = ChargeImpactedLedgerModel.builder()
                                .ledgerId(impactedLedger.getLedgerId())
                                .ledgerCode(impactedLedger.getLedgerCode())
                                .balanceImpact(impactedLedger.getBalanceImpact())
                                .allocation(impactedLedger.getAllocation())
                                .glClass(impactedLedger.getGlClass())
                                .createdBy(userProfile.getUsername())
                                .createdById(userProfile.getId())
                                .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                                .chargeId(chargeId)
                                .build();
                        chargeImpactedLedgerRepository.save(chargeImpactedLedgerModel);
                    }
                } else {
                    List<UUID> existingLedgerIds = chargeImpactedLedgerList.stream()
                            .map(ChargeImpactedLedgerModel::getLedgerId)
                            .toList();

                    impactedLedgerRequest = impactedLedgerDtoList.stream()
                            .map(ImpactedLedgerDto::getLedgerId)
                            .toList();
                    // Create a copy of list impactedLedgerRequest
                    newAddedImpactedLedgerIds = new ArrayList<>(impactedLedgerRequest);
                    // newAddedImpactedLedgerIds retains a list of newly added ledger Ids.
                    newAddedImpactedLedgerIds.removeAll(existingLedgerIds);

                    if (!newAddedImpactedLedgerIds.isEmpty()) {
                        List<ImpactedLedgerDto> newImpactedLedger = impactedLedgerDtoList.stream()
                                .filter(ledger -> newAddedImpactedLedgerIds.contains(ledger.getLedgerId()))
                                .toList();

                        for (ImpactedLedgerDto impactedLedger : newImpactedLedger) {
                            ChargeImpactedLedgerModel chargeImpactedLedgerModel = ChargeImpactedLedgerModel.builder()
                                    .ledgerId(impactedLedger.getLedgerId())
                                    .ledgerCode(impactedLedger.getLedgerCode())
                                    .balanceImpact(impactedLedger.getBalanceImpact())
                                    .allocation(impactedLedger.getAllocation())
                                    .glClass(impactedLedger.getGlClass())
                                    .createdBy(userProfile.getUsername())
                                    .createdById(userProfile.getId())
                                    .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                                    .chargeId(chargeId)
                                    .build();
                            chargeImpactedLedgerRepository.save(chargeImpactedLedgerModel);
                        }
                    }

                    // Create a copy of existingLedgerIds
                    droppedLedgerIds = new ArrayList<>(existingLedgerIds);
                    // droppedLedgerIds retains a list of ledger Ids that have been removed from the charge.
                    droppedLedgerIds.removeAll(impactedLedgerRequest);
                    if (!droppedLedgerIds.isEmpty()) {
                        for (UUID ledgerId : droppedLedgerIds) {
                            chargeImpactedLedgerRepository.markAsDeletedByLedgerIdAndChargeId(ledgerId, chargeId);
                        }
                    }
                }
            }

            log.info("ChargeService | updateImpactedLedgersByChargeId  | Impacted Ledgers updated successfully");
            return chargeImpactedLedgerRepository.findAllByChargeId(chargeId);
        } catch (Exception exception) {
            log.error("ChargeService | updateImpactedLedgersByChargeId  | error updating impacted ledgers value: {}", exception.getLocalizedMessage());
            throw new InternalErrorException("Error occurred updating impacted ledgers : " + exception.getLocalizedMessage());
        }
    }

    @Transactional
    public void deleteChargeByChargeId(UUID chargeId) {

        Optional<ChargeModel> chargeOptional = chargeModelRepository.findByChargeId(chargeId);
        if (chargeOptional.isPresent()) {
            ChargeModel charge = chargeOptional.get();
            chargeApplicableTaxRepository.findAllByChargeId(chargeId);
            chargeImpactedLedgerRepository.markAsDeletedAllByChargeId(chargeId);
            chargeValueRepository.markAsDeletedAllByChargeId(chargeId);
            chargeModelRepository.deleteById(charge.getChargeId());

            log.info("ChargeService | deleteChargeByChargeId | charge with chargeId " + chargeId + " deleted successfully");
        } else {
            throw new NotFoundException(String.format("Charge with the chargeId %s not found", chargeId));
        }
    }

    @SneakyThrows
    private ChargeResponseDto getChargeResponseDto(ChargeModel chargeModel, Collection<ChargeValueModel> chargeValueModels, UUID chargeId,
                                                   List<ChargeApplicableTaxModel> chargeApplicableTaxes,
                                                   List<ChargeImpactedLedgerModel> impactedLedgers) {

        List<ImpactedLedgerDto> impactedLedgerDtos = new ArrayList<>();
        if (impactedLedgers != null) {
            for (ChargeImpactedLedgerModel impactedLedgerModel : impactedLedgers) {
                ImpactedLedgerDto impactedLedgerDto = new ImpactedLedgerDto();
                BeanUtils.copyProperties(impactedLedgerModel, impactedLedgerDto);
                impactedLedgerDtos.add(impactedLedgerDto);
            }
        }

        List<ChargeApplicableTaxDto> chargeApplicableTaxDtos = new ArrayList<>();
        if (chargeApplicableTaxes != null) {
            for (ChargeApplicableTaxModel chargeApplicableTaxModel : chargeApplicableTaxes) {
                ChargeApplicableTaxDto chargeApplicableTaxDto = new ChargeApplicableTaxDto();
                BeanUtils.copyProperties(chargeApplicableTaxModel, chargeApplicableTaxDto);
                chargeApplicableTaxDtos.add(chargeApplicableTaxDto);
            }
        }

        List<ChargeValue> chargeValuesDtos = new ArrayList<>();
        if (chargeValueModels != null) {
            for (ChargeValueModel chargeValueModel : chargeValueModels) {
                ChargeValue chargeValueDto = new ChargeValue();
                BeanUtils.copyProperties(chargeValueModel, chargeValueDto);
                chargeValuesDtos.add(chargeValueDto);
            }
        }

        return ChargeResponseDto.builder()
                .chargeId(chargeId)
                .name(chargeModel.getName())
                .description(chargeModel.getDescription())
                .currency(chargeModel.getCurrency())
                .currencyId(chargeModel.getCurrencyId())
                .charge_value(chargeValuesDtos)
                .accountingEventType(chargeModel.getAccountingEvent())
                .impactedLedgers(impactedLedgerDtos)
                .chargeApplicableTaxArray(chargeApplicableTaxDtos)
                .build();
    }
}

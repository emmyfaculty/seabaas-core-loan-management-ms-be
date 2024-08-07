package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.ChargeValue;
import com.bazaratech.seabaas.dto.request.ChargeApplicableTaxDto;
import com.bazaratech.seabaas.dto.request.ChargeRequestDto;
import com.bazaratech.seabaas.dto.request.ImpactedLedgerDto;
import com.bazaratech.seabaas.dto.response.ChargeResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.ChargeApplicableTaxModel;
import com.bazaratech.seabaas.model.ChargeImpactedLedgerModel;
import com.bazaratech.seabaas.model.ChargeModel;
import com.bazaratech.seabaas.model.ChargeValueModel;
import com.bazaratech.seabaas.repository.ChargeApplicableTaxRepository;
import com.bazaratech.seabaas.repository.ChargeImpactedLedgerRepository;
import com.bazaratech.seabaas.repository.ChargeModelRepository;
import com.bazaratech.seabaas.repository.ChargeValueRepository;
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
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ChargeService {

    private final ChargeModelRepository chargeModelRepository;
    private final ChargeValueRepository chargeValueRepository;
    private final ChargeApplicableTaxRepository chargeApplicableTaxRepository;
    private final ChargeImpactedLedgerRepository chargeImpactedLedgerRepository;
    private final ObjectMapper objectMapper;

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
    public List<ChargeResponseDto> createChargesInBulkByLoanId(List<ChargeRequestDto> chargeRequestList, UserProfileDto userProfileDto,
                                                               UUID loanRequestId, Boolean isRequest, AccountEventEnum accountEventEnum) {
        List<ChargeResponseDto> chargeResponseDtoList = new ArrayList<>();
        List<ChargeModel> existingCharges = isRequest ? chargeModelRepository.findAllByLoanRequestId(loanRequestId) : chargeModelRepository.findAllByLoanId(loanRequestId);
        if (existingCharges != null && existingCharges.size() > 0) {
            for (ChargeModel existingChargeModel : existingCharges) {
                chargeApplicableTaxRepository.deleteAllByChargeId(existingChargeModel.getChargeId());
                chargeImpactedLedgerRepository.deleteAllByChargeId(existingChargeModel.getChargeId());
                chargeValueRepository.deleteAllByChargeId(existingChargeModel.getChargeId());
                chargeModelRepository.deleteById(existingChargeModel.getChargeId());
            }
        }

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
                        .createdBy(userProfileDto.getUsername())
                        .createdById(userProfileDto.getId())
                        .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                        .loanRequestId(isRequest ? loanRequestId : null)
                        .loanId(loanId)
                        .build();

                ChargeModel savedChargeModel = chargeModelRepository.save(chargeModel);
                UUID chargeId = savedChargeModel.getChargeId();
                Collection<ChargeValueModel> savedChargeValues = createChargeValue(chargeId, chargeRequestDto, userProfileDto);
                List<ChargeApplicableTaxModel> savedChargeApplicableTaxes = createTax(savedChargeModel, chargeRequestDto.getChargeApplicableTaxArray(), userProfileDto);
                List<ChargeImpactedLedgerModel> savedImpactedLedgers = createImpactedLedgers(savedChargeModel, chargeRequestDto.getImpactedLedgers(), userProfileDto);

                ChargeResponseDto chargeResponseDto = getChargeResponseDto(savedChargeModel, savedChargeValues, chargeId,
                        savedChargeApplicableTaxes, savedImpactedLedgers);
                chargeResponseDtoList.add(chargeResponseDto);
            } catch (Exception exception) {
                log.error("ChargeService | createCharge  | error creating charge: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred creating a charge: " + exception.getLocalizedMessage());
            }
        }
        if (chargeResponseDtoList.size() > 0) {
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
            throw new BadRequestException(String.format("Charge with chargeId %s not found", chargeId));
        }
    }

    @Transactional
    public ResponseBodyWrapperDto<List<ChargeResponseDto>> getAllChargesByLoanIdOrRequestId(UUID loanId, Boolean isRequest) {

        List<ChargeModel> chargeModelList;
        List<ChargeResponseDto> loanChargesList = new ArrayList<>();
        String recordType = "loan request";

        if (isRequest) {
            chargeModelList = chargeModelRepository.findAllByLoanRequestId(loanId);
        } else {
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
            return new ResponseBodyWrapperDto<>(
                    ResponseStatusDto.builder()
                            .statusCode(String.valueOf(HttpStatus.OK.value()))
                            .statusDesc("Charges fetched successfully")
                            .build(),
                    loanChargesList
            );
        } catch (Exception exception) {
            log.error("ChargeService | getAllChargesByLoanIdOrRequestId  | error fetching charges for : {} Id : {} : Error {}", recordType, loanId, exception.getLocalizedMessage());
            throw new InternalErrorException(String.format("Error occurred fetching charges for : %s Id : %s : Error %s ", recordType, loanId, exception.getLocalizedMessage()));
        }
    }

    @Transactional(Transactional.TxType.REQUIRED)
    @SneakyThrows
    public Collection<ChargeValueModel> createChargeValue(UUID chargeId, ChargeRequestDto chargeRequestDto,
                                                          UserProfileDto userProfileDto) {
        Optional<ChargeModel> chargeOptional = chargeModelRepository.findById(chargeId);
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
                            .createdBy(userProfileDto.getUsername())
                            .createdById(userProfileDto.getId())
                            .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                            .build();

                    chargeValueModels.add(chargeValueModel);
                }
                if (chargeValueModels.size() > 0) {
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
    public List<ChargeApplicableTaxModel> createTax(ChargeModel savedChargeModel, List<ChargeApplicableTaxDto> applicableTaxList,
                                                    UserProfileDto userProfileDto) {
        UUID chargeId = savedChargeModel.getChargeId();
        List<ChargeApplicableTaxModel> chargeApplicableTaxModels = null;
        if (chargeId != null && applicableTaxList != null) {
            try {
                log.info("ChargeService | createTax  | request to create tax | payload {}", applicableTaxList);

                Collection<ChargeApplicableTaxModel> chargeApplicableTaxModelCollection = new HashSet<>();
                for (ChargeApplicableTaxDto chargeApplicableTax : applicableTaxList) {
                    ChargeApplicableTaxModel chargeApplicableTaxModel = ChargeApplicableTaxModel.builder()
                            .taxId(chargeApplicableTax.getTaxId())
                            .taxName(chargeApplicableTax.getTaxName())
                            .createdBy(userProfileDto.getUsername())
                            .createdById(userProfileDto.getId())
                            .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                            .chargeId(savedChargeModel.getChargeId())
                            .build();
                    chargeApplicableTaxModelCollection.add(chargeApplicableTaxModel);
                }

                chargeApplicableTaxModels = chargeApplicableTaxRepository.saveAll(chargeApplicableTaxModelCollection);
                log.info("ChargeService | createTax  | Tax value created successfully");
            } catch (Exception exception) {
                log.error("ChargeService | createTax  | error creating tax value: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred creating a tax value: " + exception.getLocalizedMessage());
            }
        }
        return chargeApplicableTaxModels;
    }

    @Transactional(Transactional.TxType.REQUIRED)
    public List<ChargeImpactedLedgerModel> createImpactedLedgers(ChargeModel chargeModel, List<ImpactedLedgerDto> impactedLedgerList,
                                                                 UserProfileDto userProfileDto) {
        List<ChargeImpactedLedgerModel> chargeImpactedLedgerModels = null;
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
                            .createdBy(userProfileDto.getUsername())
                            .createdById(userProfileDto.getId())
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
    public ResponseBodyWrapperDto updateChargeByChargeId(UUID chargeId, ChargeRequestDto chargeRequestDto,
                                                         UserProfileDto userProfileDto, AccountEventEnum accountEventEnum) {

        Optional<ChargeModel> chargeModelOptional = chargeModelRepository.findByChargeId(chargeId);
        if (chargeModelOptional.isPresent()) {
            try {
                log.info("ChargeService | updateChargeByChargeId  | request to update charge | payload {}", objectMapper.writeValueAsString(chargeRequestDto));

                ChargeModel existingChargeModel = chargeModelOptional.get();

                existingChargeModel.setName(chargeRequestDto.getName());
                existingChargeModel.setCurrency(chargeRequestDto.getCurrency());
                existingChargeModel.setAccountingEvent(accountEventEnum);
                existingChargeModel.setCurrencyId(chargeRequestDto.getCurrencyId());
                existingChargeModel.setDescription(chargeRequestDto.getDescription());
                existingChargeModel.setLastModifiedBy(userProfileDto.getUsername());
                existingChargeModel.setLastModifiedById(userProfileDto.getId());
                existingChargeModel.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                ChargeModel updatedChargeModel = chargeModelRepository.save(existingChargeModel);


                Collection<ChargeValueModel> updatedChargeValues = updateChargeValueByChargeId(chargeId, chargeRequestDto, userProfileDto);
                List<ChargeApplicableTaxModel> updatedChargeApplicableTaxes = updateTaxByChargeId(chargeId, chargeRequestDto.getChargeApplicableTaxArray(), userProfileDto);
                List<ChargeImpactedLedgerModel> updatedImpactedLedgers = updateImpactedLedgersByChargeId(chargeId, chargeRequestDto.getImpactedLedgers(), userProfileDto);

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
    public List<ChargeResponseDto> updateChargesInBulkByLoanId(List<ChargeRequestDto> chargeRequestList, UserProfileDto userProfileDto,
                                                               UUID loanRequestId, Boolean isRequest) {

        List<ChargeModel> existingCharges = isRequest ? chargeModelRepository.findAllByLoanRequestId(loanRequestId) : chargeModelRepository.findAllByLoanId(loanRequestId);
        String recordType = isRequest ? "loan request" : "loan";
        List<ChargeResponseDto> chargeResponseDtoList;
        if (existingCharges != null && existingCharges.size() > 0) {
            for (ChargeModel existingChargeModel : existingCharges) {
                chargeApplicableTaxRepository.deleteAllByChargeId(existingChargeModel.getChargeId());
                chargeImpactedLedgerRepository.deleteAllByChargeId(existingChargeModel.getChargeId());
                chargeValueRepository.deleteAllByChargeId(existingChargeModel.getChargeId());
                chargeModelRepository.deleteById(existingChargeModel.getChargeId());
            }
        }

        chargeResponseDtoList = createChargesInBulkByLoanId(chargeRequestList, userProfileDto, loanRequestId, isRequest, AccountEventEnum.Disbursement);
        log.info("ChargeService | updateChargesInBulkByLoanId | charges update for {} Id {} executed successfully", recordType, loanRequestId);
        return chargeResponseDtoList;
    }

    @Transactional
    public Collection<ChargeValueModel> updateChargeValueByChargeId(UUID chargeId, ChargeRequestDto chargeRequestDto,
                                                                    UserProfileDto userProfileDto) {

        List<ChargeValueModel> existingChargeValueModels = chargeValueRepository.findAllByChargeId(chargeId);

        try {
            log.info("ChargeService | updateChargeValueByChargeId  | request to update charge value | payload {}", objectMapper.writeValueAsString(chargeRequestDto));

            if (chargeRequestDto.getChargeValue() != null) {
                if (existingChargeValueModels != null) {
                    existingChargeValueModels.forEach(chargeValueModel ->
                            chargeValueRepository.deleteByChargeValueIdAndChargeId(chargeValueModel.getChargeValueId(), chargeId));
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
                            .createdBy(userProfileDto.getUsername())
                            .createdById(userProfileDto.getId())
                            .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                            .build();
                    chargeValueModels.add(chargeValueModel);
                }
                if (chargeValueModels.size() > 0) {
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
    public List<ChargeApplicableTaxModel> updateTaxByChargeId(UUID chargeId, List<ChargeApplicableTaxDto> chargeApplicableTaxDtoList, UserProfileDto userProfileDto) {

        List<ChargeApplicableTaxModel> chargeApplicableTaxList = chargeApplicableTaxRepository.findAllByChargeId(chargeId);

        try {
            log.info("ChargeService | updateTaxByChargeId  | request to update tax | payload {}", objectMapper.writeValueAsString(chargeApplicableTaxDtoList));
            List<UUID> taxIdsRequest;
            List<UUID> droppedTaxIds;
            List<UUID> newTaxIds;
            if (chargeApplicableTaxDtoList == null) {
                if (chargeApplicableTaxList != null) {
                    droppedTaxIds = chargeApplicableTaxList.stream()
                            .map(ChargeApplicableTaxModel::getTaxId)
                            .collect(Collectors.toList());
                    if (droppedTaxIds.size() > 0) {
                        for (UUID taxId : droppedTaxIds) {
                            chargeApplicableTaxRepository.deleteByTaxIdAndChargeId(taxId, chargeId);
                        }
                    }
                }
            } else {
                if (chargeApplicableTaxList == null) {
                    // Persist the tax array into DB.
                    for (ChargeApplicableTaxDto chargeApplicableTax : chargeApplicableTaxDtoList) {
                        ChargeApplicableTaxModel chargeApplicableTaxModel = ChargeApplicableTaxModel.builder()
                                .taxId(chargeApplicableTax.getTaxId())
                                .taxName(chargeApplicableTax.getTaxName())
                                .createdBy(userProfileDto.getUsername())
                                .createdById(userProfileDto.getId())
                                .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                                .chargeId(chargeId)
                                .build();
                        chargeApplicableTaxRepository.save(chargeApplicableTaxModel);
                    }
                } else {
                    List<UUID> existingTaxIds = chargeApplicableTaxList.stream()
                            .map(ChargeApplicableTaxModel::getTaxId)
                            .toList();

                    taxIdsRequest = chargeApplicableTaxDtoList.stream()
                            .map(ChargeApplicableTaxDto::getTaxId)
                            .collect(Collectors.toList());

                    // Create a copy of list taxIdsRequest
                    newTaxIds = new ArrayList<>(taxIdsRequest);
                    // newTaxIds retains a list of newly added tax Ids.
                    newTaxIds.removeAll(existingTaxIds);

                    if (newTaxIds.size() > 0) {
                        List<ChargeApplicableTaxDto> newTaxes = chargeApplicableTaxDtoList.stream()
                                .filter(tax -> newTaxIds.contains(tax.getTaxId()))
                                .toList();

                        for (ChargeApplicableTaxDto chargeApplicableTax : newTaxes) {
                            ChargeApplicableTaxModel chargeApplicableTaxModel = ChargeApplicableTaxModel.builder()
                                    .taxId(chargeApplicableTax.getTaxId())
                                    .taxName(chargeApplicableTax.getTaxName())
                                    .createdBy(userProfileDto.getUsername())
                                    .createdById(userProfileDto.getId())
                                    .dateCreated(Timestamp.valueOf(LocalDateTime.now()))
                                    .chargeId(chargeId)
                                    .build();
                            chargeApplicableTaxRepository.save(chargeApplicableTaxModel);
                        }
                    }

                    // Create a copy of existingTaxIds
                    droppedTaxIds = new ArrayList<>(existingTaxIds);
                    // droppedTaxIds retains a list of tax Ids that have been removed from the charge.
                    droppedTaxIds.removeAll(taxIdsRequest);
                    if (droppedTaxIds.size() > 0) {
                        for (UUID taxId : droppedTaxIds) {
                            chargeApplicableTaxRepository.deleteByTaxIdAndChargeId(taxId, chargeId);
                        }
                    }
                }
            }

            log.info("ChargeService | updateTaxByChargeId  | Tax value updated successfully");
            return chargeApplicableTaxRepository.findAllByChargeId(chargeId);
        } catch (Exception exception) {
            log.error("ChargeService | updateTaxByChargeId  | error updating tax value: {}", exception.getLocalizedMessage());
            throw new InternalErrorException("Error occurred updating a tax value: " + exception.getLocalizedMessage());
        }
    }

    @Transactional
    public List<ChargeImpactedLedgerModel> updateImpactedLedgersByChargeId(UUID chargeId, List<ImpactedLedgerDto> impactedLedgerDtoList,
                                                                           UserProfileDto userProfileDto) {

        List<ChargeImpactedLedgerModel> chargeImpactedLedgerList = chargeImpactedLedgerRepository.findAllByChargeId(chargeId);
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
                    if (droppedLedgerIds.size() > 0) {
                        for (UUID ledgerId : droppedLedgerIds) {
                            chargeImpactedLedgerRepository.deleteByLedgerIdAndChargeId(ledgerId, chargeId);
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
                                .createdBy(userProfileDto.getUsername())
                                .createdById(userProfileDto.getId())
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
                            .collect(Collectors.toList());
                    // Create a copy of list impactedLedgerRequest
                    newAddedImpactedLedgerIds = new ArrayList<>(impactedLedgerRequest);
                    // newAddedImpactedLedgerIds retains a list of newly added ledger Ids.
                    newAddedImpactedLedgerIds.removeAll(existingLedgerIds);

                    if (newAddedImpactedLedgerIds.size() > 0) {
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
                                    .createdBy(userProfileDto.getUsername())
                                    .createdById(userProfileDto.getId())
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
                    if (droppedLedgerIds.size() > 0) {
                        for (UUID ledgerId : droppedLedgerIds) {
                            chargeImpactedLedgerRepository.deleteByLedgerIdAndChargeId(ledgerId, chargeId);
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
            chargeApplicableTaxRepository.deleteAllByChargeId(chargeId);
            chargeImpactedLedgerRepository.deleteAllByChargeId(chargeId);
            chargeValueRepository.deleteAllByChargeId(chargeId);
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

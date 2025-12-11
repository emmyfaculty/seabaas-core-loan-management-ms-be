//package co.peerless.seabaas.services;
//
//import co.peerless.seabaas.client.account.management.AccountManagementClient;
//import co.peerless.seabaas.client.account.management.AccountUpdateRequestDto;
//import co.peerless.seabaas.client.account.management.AccountUpdateResponseDto;
//import co.peerless.seabaas.client.account.management.ExpireOverdraftRequestDto;
//import co.peerless.seabaas.client.account.management.ExpireOverdraftResponseDto;
//import co.peerless.seabaas.client.account.retriever.AccountRetrieverClient;
//import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
//import co.peerless.seabaas.client.charge.ChargeDetailRetriever;
//import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
//import co.peerless.seabaas.client.tax.TaxDetailRetriever;
//import co.peerless.seabaas.client.user.UserProfileDto;
//import co.peerless.seabaas.dto.AccountingEntryDto;
//import co.peerless.seabaas.dto.ChargesTaxesPenaltyDto;
//import co.peerless.seabaas.dto.ProductResponseDto;
//import co.peerless.seabaas.dto.request.ChargeApplicableTaxDto;
//import co.peerless.seabaas.dto.request.OverdraftContractDto;
//import co.peerless.seabaas.dto.request.OverdraftTransactionDto;
//import co.peerless.seabaas.dto.request.TransactionJournalDto;
//import co.peerless.seabaas.dto.request.TransactionJournalDto.CreditEntries;
//import co.peerless.seabaas.dto.request.TransactionJournalDto.DebitEntries;
//import co.peerless.seabaas.dto.response.ChargeResponseBodyDto;
//import co.peerless.seabaas.dto.response.JournalResponseStatus;
//import co.peerless.seabaas.dto.response.OverDraftTransactionResponseDto;
//import co.peerless.seabaas.dto.response.RecordDashboardSummaryDto;
//import co.peerless.seabaas.dto.response.TaxResponseBodyDto;
//import co.peerless.seabaas.enums.AccountEventEnum;
//import co.peerless.seabaas.enums.ChargeAndTaxApplicableType;
//import co.peerless.seabaas.enums.ChargeType;
//import co.peerless.seabaas.enums.LoanTenorPeriod;
//import co.peerless.seabaas.enums.OverdraftContractStatus;
//import co.peerless.seabaas.enums.OverdraftRolloverSpecificationEnum;
//import co.peerless.seabaas.enums.OverdraftTransactionTypeEnum;
//import co.peerless.seabaas.enums.ProductTypeEnum;
//import co.peerless.seabaas.exceptions.AccountOperationException;
//import co.peerless.seabaas.exceptions.BadRequestException;
//import co.peerless.seabaas.exceptions.InsufficientFundsException;
//import co.peerless.seabaas.exceptions.InternalErrorException;
//import co.peerless.seabaas.exceptions.NotFoundException;
//import co.peerless.seabaas.model.cams.Accounts;
//import co.peerless.seabaas.model.lms.OverdraftContractModel;
//import co.peerless.seabaas.model.lms.OverdraftSessionModel;
//import co.peerless.seabaas.model.lms.OverdraftTransactionModel;
//import co.peerless.seabaas.repository.cams.AccountsRepository;
//import co.peerless.seabaas.repository.lms.OverdraftContractRepository;
//import co.peerless.seabaas.repository.lms.OverdraftSessionRepository;
//import co.peerless.seabaas.repository.lms.OverdraftTransactionRepository;
//import co.peerless.seabaas.util.CommonUtil;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.google.gson.Gson;
//import jakarta.validation.Valid;
//import lombok.extern.slf4j.Slf4j;
//import org.apache.commons.lang.StringUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.data.domain.Page;
//import org.springframework.data.domain.Pageable;
//import org.springframework.data.jpa.domain.Specification;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.ResponseEntity;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//import org.springframework.web.client.HttpClientErrorException;
//import org.springframework.web.client.HttpServerErrorException;
//import org.springframework.web.client.ResourceAccessException;
//
//import java.math.BigDecimal;
//import java.math.RoundingMode;
//import java.sql.Timestamp;
//import java.time.LocalDate;
//import java.time.LocalDateTime;
//import java.util.ArrayList;
//import java.util.Collection;
//import java.util.List;
//import java.util.Optional;
//import java.util.UUID;
//
//import static co.peerless.seabaas.services.LoanService.ACTIVE;
//import static co.peerless.seabaas.util.CommonUtil.getLoanTenorInDays;
//import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
//import static co.peerless.seabaas.util.Constants.OVERDRAFT_USAGE_EVENT;
//import static co.peerless.seabaas.util.Constants.TRANSACTION_CATEGORY;
//import static co.peerless.seabaas.util.Constants.TRANSACTION_SOURCE;
//import static co.peerless.seabaas.util.Constants.TRANSACTION_SUBSOURCE;
//import static co.peerless.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;
//
///**
// * Service class responsible for booking overdrafts, updating overdrafts,
// * cancelling overdrafts, and registering overdraft transactions.
// * <p>
// * This service provides the core business logic for handling overdraft-related
// * operations, including managing overdraft limits, processing overdraft
// * transactions, and ensuring proper overdraft management for customer accounts.
// * </p>
// *
// */
//@Service
//@Slf4j
//public class OverdraftService {
//    private final RetrieveProductCreditFactoryDetails productDetails;
//    private final OverdraftContractRepository overdraftContractRepository;
//    private final OverdraftSessionRepository overdraftSessionRepository;
//    private final OverdraftTransactionRepository overdraftTransactionRepository;
//    private final AccountManagementClient accountManagementClient;
//    private final LoanDisbursementService loanDisbursementService;
//    private final AccountRetrieverClient accountRetrieverClient;
//    private final ChargeDetailRetriever chargeDetailRetriever;
//    private final TaxDetailRetriever taxDetailRetriever;
//    private final ObjectMapper objectMapper;
//    private final String branchCode = "HQ";
//    private final String SYSTEM_NAME = "loan management service";
//    private final CommonUtil commonUtil;
//    private final Gson gson;
//    private AccountsRepository accountsRepository;
//
////    @Autowired
////    private LoggerUtil log;
//
//    @Autowired
//    public OverdraftService(
//            AccountsRepository accountsRepository,
//            RetrieveProductCreditFactoryDetails productDetails, ObjectMapper objectMapper,
//            LoanDisbursementService loanDisbursementService, OverdraftContractRepository overdraftContractRepository,
//            AccountManagementClient accountManagementClient,
//            OverdraftTransactionRepository overdraftTransactionRepository,
//            OverdraftSessionRepository overdraftSessionRepository, AccountRetrieverClient accountRetrieverClient,
//            ChargeDetailRetriever chargeDetailRetriever, TaxDetailRetriever taxDetailRetriever,
//            CommonUtil commonUtil, Gson gson) {
//        this.accountsRepository = accountsRepository;
//        this.productDetails = productDetails;
//        this.overdraftContractRepository = overdraftContractRepository;
//        this.accountManagementClient = accountManagementClient;
//        this.overdraftTransactionRepository = overdraftTransactionRepository;
//        this.overdraftSessionRepository = overdraftSessionRepository;
//        this.accountRetrieverClient = accountRetrieverClient;
//        this.objectMapper = objectMapper;
//        this.loanDisbursementService = loanDisbursementService;
//        this.chargeDetailRetriever = chargeDetailRetriever;
//        this.taxDetailRetriever = taxDetailRetriever;
//        this.commonUtil = commonUtil;
//        this.gson = gson;
//    }
//
//    public OverdraftContractModel createOverdraftContract(OverdraftContractDto overdraftContractDto) {
//
//        ProductResponseDto productResponseDto;
//        OverdraftContractModel overdraftContractModel = new OverdraftContractModel();
//        UUID accountUUID = null;
//
//        BigDecimal overdraftLimit = overdraftContractDto.getOverdraftLimit();
//        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
//
//        String token = CommonUtil.getCurrentUserToken();
//
//        try {
//
//            productResponseDto = productDetails.retrieveProductDetails(overdraftContractDto.getProductId());
//            log.info("Overdraft Product Response: {}", objectMapper.writeValueAsString(productResponseDto));
//
//            if (!productResponseDto.getResponseData().getProductTypeName().equals(ProductTypeEnum.Overdraft.toString())) {
//                log.error("Overdraft Create | Exception: product not an overdraft product");
//                throw new InternalErrorException("Overdraft Create | Exception: product not an overdraft product");
//            }
//
//            if (productResponseDto.getResponseData().getMaxLoanPrincipal()
//                    .compareTo(overdraftContractDto.getOverdraftLimit()) < 0
//                    || productResponseDto.getResponseData().getMinLoanPrincipal()
//                            .compareTo(overdraftContractDto.getOverdraftLimit()) > 0) {
//                log.error("Overdraft Create | Exception: overdraft limit not within product limit range");
//                throw new InternalErrorException(
//                        "Overdraft Create | Exception: overdraft limit not within product limit range");
//            }
//
//            // get account details
//            ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
//                    .fetchAccountDetails(overdraftContractDto.getAccountNumber(),
//                            CommonUtil.prependBearerToAccessToken(token));
//
//            log.info("Overdraft Create | Account Details: {}", objectMapper.writeValueAsString(accountdetails));
//
//            if (accountdetails.getBody().getValue() == null) {
//                throw new NotFoundException("Account not found");
//            }
//
//            accountUUID = UUID.fromString(accountdetails.getBody().getValue().getAccountUUID());
//
//            // check if overdraft contract already exists
//            if (!overdraftContractRepository.findByAccountUUIDAndStatusIn(accountUUID,
//                    List.of(OverdraftContractStatus.ACTIVE, OverdraftContractStatus.INACTIVE)).isEmpty()) {
//                throw new InternalErrorException("Overdraft contract already exists for account");
//            }
//
//            //TODO: We need to know if this is used for renewing expired or closed contracts, otherwise we may create the possibility for multiple overdrafts on a single account.
//            //TODO: We need to know if this is used for renewing expired or closed contracts, otherwise we may create the possibility for multiple overdrafts on a single account.
//            if (overdraftContractDto.getOverdraftLimit() == null
//                    || BigDecimal.ZERO.equals(overdraftContractDto.getOverdraftLimit()) || overdraftContractDto.getOverdraftLimit().toString().isBlank()) {
//                overdraftContractModel.setMaxPrincipalLimit(productResponseDto.getResponseData().getMaxLoanPrincipal());
//            } else {
//                overdraftContractModel.setMaxPrincipalLimit(overdraftContractDto.getOverdraftLimit());
//            }
//
//            if (overdraftContractDto.getInterestRate() == null
//                    || BigDecimal.ZERO.equals(overdraftContractDto.getInterestRate()) || overdraftContractDto.getInterestRate().toString().isBlank()) {
//                overdraftContractModel.setInterestRate(productResponseDto.getResponseData().getMaxInterestRate());
//            } else {
//                overdraftContractModel.setInterestRate(overdraftContractDto.getInterestRate());
//            }
//
//            if (overdraftContractDto.getTenor() == null || overdraftContractDto.getTenor() == 0 || overdraftContractDto.getTenor().toString().isBlank()) {
//                overdraftContractModel.setDueDateDurationValue(365);
//            } else {
//                overdraftContractModel.setDueDateDurationValue(overdraftContractDto.getTenor());
//            }
//
//            if (overdraftContractDto.getTenorPeriod() == null || overdraftContractDto.getTenorPeriod().toString().isBlank()) {
//                overdraftContractModel.setDueDateDuration(LoanTenorPeriod.DAYS);
//            } else {
//                overdraftContractModel.setDueDateDuration(overdraftContractDto.getTenorPeriod());
//            }
//
//            if (overdraftContractDto.getRolloverSpecification() == null || overdraftContractDto.getRolloverSpecification().toString().isBlank()) {
//                overdraftContractModel.setOverdraftRolloverSpecification(OverdraftRolloverSpecificationEnum.AUTOMATIC);
//            } else {
//                overdraftContractModel
//                        .setOverdraftRolloverSpecification(overdraftContractDto.getRolloverSpecification());
//            }
//
//            if (overdraftContractDto.getExpiryDate() == null || overdraftContractDto.getExpiryDate().toString().isBlank()) {
//                overdraftContractModel.setExpiryDate(LocalDate.now().plusDays(365));
//            } else {
//                overdraftContractModel.setExpiryDate(overdraftContractDto.getExpiryDate());
//            }
//
//            int tenorDateOffset = getLoanTenorInDays(overdraftContractModel.getDueDateDuration());
//            overdraftContractModel.setTenorDate(LocalDate.now().plusDays(tenorDateOffset));
//
//            overdraftContractModel.setAccountNumber(overdraftContractDto.getAccountNumber());
//            overdraftContractModel.setPenalRate(overdraftContractDto.getPenalRate());
//            overdraftContractModel.setAccountName(accountdetails.getBody().getValue().getAccountName());
//            overdraftContractModel.setAccountUUID(accountUUID);
//            overdraftContractModel.setCustomerId(overdraftContractDto.getCustomerId());
//            overdraftContractModel.setProductId(overdraftContractDto.getProductId());
//            overdraftContractModel.setProductName(productResponseDto.getResponseData().getName());
//            overdraftContractModel.setMinPrincipalLimit(productResponseDto.getResponseData().getMinLoanPrincipal());
//            overdraftContractModel.setTotalPrincipal(BigDecimal.ZERO);
//            overdraftContractModel.setStatus(OverdraftContractStatus.ACTIVE); // Overdrafts will now be active as default.
//            overdraftContractModel.setCurrency(productResponseDto.getResponseData().getCurrency());
//            overdraftContractModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//            overdraftContractModel.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//            overdraftContractModel.setInitiatedById(overdraftContractDto.getInitiatedById());
//            overdraftContractModel.setInitiatedByName(overdraftContractDto.getInitiatedByName());
//            overdraftContractModel.setApprovedById(overdraftContractDto.getApprovedById());
//            overdraftContractModel.setApprovedByName(overdraftContractDto.getApprovedByName());
//            overdraftContractModel.setCrms(overdraftContractDto.getCRMS());
//
//            if (overdraftContractDto.getCharges() != null && overdraftContractDto.getCharges().getCharges() != null) {
//                overdraftContractDto.getCharges().getCharges().forEach(charge -> {
//
//                    if (charge.getAccountingEventType().equals(AccountEventEnum.OverdraftMapping)) {
//                        BigDecimal chargeAmount = BigDecimal.ZERO;
//
//                        if (charge.getChargeValue() != null && !charge.getChargeValue().isEmpty() && charge
//                                .getChargeValue().get(0).getCharge_amount_type().equals(ChargeType.PERCENTAGE)) {
//
//                            //Validate percentage charge is between 0.01 - 100
//                            BigDecimal chargeRate = charge.getChargeValue().get(0).getCharge_amount();
//
//                            if (chargeRate.compareTo(BigDecimal.valueOf(0.01)) < 0 && chargeRate.compareTo(BigDecimal.valueOf(100)) > 0) {
//                                throw new InternalErrorException(String.format("Invalid overdraft percentage charge rate %.2f provided", chargeRate));
//                            }
//
//                            chargeAmount = overdraftContractModel.getMaxPrincipalLimit().multiply(
//                                    chargeRate).divide(new BigDecimal(100), 2, RoundingMode.HALF_DOWN);
//                        } else if (charge.getChargeValue() != null && !charge.getChargeValue().isEmpty()
//                                && charge.getChargeValue().get(0).getCharge_amount_type().equals(ChargeType.FIXED)) {
//                            chargeAmount = charge.getChargeValue().get(0).getCharge_amount();
//                        }
//
//                        try {
//                            if (charge.getImpactedLedgers() != null && !charge.getImpactedLedgers().isEmpty()
//                                    && chargeAmount.compareTo(BigDecimal.ZERO) > 0) {
//                                postJournalMappingCharges(overdraftContractModel, chargeAmount,
//                                        charge.getImpactedLedgers().get(0).getLedgerCode());
//                            }
//                        } catch (Exception e) {
//                            log.error("Overdraft Create | Exception: ", e);
//                            throw new InternalErrorException(
//                                    " Error posting journal for overdraft contract mapping (Charges): "
//                                    + e.getLocalizedMessage());
//                        }
//
//                        // get charge for tax
//                        try {
//                            if (charge.getChargeApplicableTaxArray() != null
//                                    && !charge.getChargeApplicableTaxArray().isEmpty()) {
//                                for (ChargeApplicableTaxDto tax : charge.getChargeApplicableTaxArray()) {
//                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(
//                                            tax.getTaxId().toString(),
//                                            CommonUtil.prependBearerToAccessToken(token));
//
//                                    postJournalMappingTaxes(overdraftContractModel, taxResponseBodyDto,
//                                            CommonUtil.prependBearerToAccessToken(token), chargeAmount);
//
//                                }
//                            }
//                        } catch (Exception e) {
//                            log.error("Overdraft Create | Exception: ", e);
//                            throw new InternalErrorException(
//                                    " Error posting journal for overdraft contract mapping (Taxes): "
//                                    + e.getLocalizedMessage());
//                        }
//
//                    }
//
//                });
//            }
//
//            log.info("Overdraft Product Response: {}", objectMapper.writeValueAsString(productResponseDto));
//
//        } catch (Exception e) {
//            log.error("Overdraft Create | Exception: ", e);
//            throw new InternalErrorException(" Error retreving account details : " + e.getLocalizedMessage());
//        }
//
//        try {
//            // post journal entry for overdraft mapping
//            postJournalMapping(overdraftContractModel);
//        } catch (Exception e) {
//            log.error("Overdraft Create | Exception: ", e);
//            throw new InternalErrorException(
//                    " Error posting journal for overdraft contract mapping: " + e.getLocalizedMessage());
//        }
//
//        try {
//
//            // Update Account, to include overdraft
//            AccountUpdateRequestDto instanceOfAccountUpdateRequestDto = new AccountUpdateRequestDto();
//            AccountUpdateRequestDto accountUpdateRequestDto = commonUtil.populateAccountUpdateParentLedgersAndNewProductCode(overdraftContractDto, instanceOfAccountUpdateRequestDto);
//            accountUpdateRequestDto.setAccountUuid(accountUUID.toString());
//            accountUpdateRequestDto.setLedgerDescription("Overdraft Contract creation");
//            accountUpdateRequestDto.setApprovedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname());
//            accountUpdateRequestDto.setOverdraftLimit(overdraftLimit);
//            accountUpdateRequestDto.setHasOverdraft(true);
//
//            // token = CommonUtil.prependBearerToAccessToken(token);
//            log.info("Overdraft Create | Account Update Request: {}",
//                    objectMapper.writeValueAsString(accountUpdateRequestDto));
//            ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
//                    .updateAccount(accountUpdateRequestDto, CommonUtil.getCurrentUserToken());
//
//            log.info("Overdraft Create | Account Update Response: {}", response);
//
//            if (response.getStatusCode().is2xxSuccessful()) { // Create overdraft contract if account update is
//                // successfuf
//
//                Collection<ChargesTaxesPenaltyDto> chargesTaxesPenaltyDto = new ArrayList<>();
//
//                try {
//                    if (productResponseDto.getResponseData()
//                            .getChargeAndTaxResponse().getChargesTaxesPenalties() != null) {
//                        chargesTaxesPenaltyDto = productResponseDto.getResponseData()
//                                .getChargeAndTaxResponse().getChargesTaxesPenalties();
//
//                        applyChargeToOverdraft(overdraftContractModel, OVERDRAFT_USAGE_EVENT, chargesTaxesPenaltyDto,
//                                token);
//                        applyTaxToOverdraft(overdraftContractModel, OVERDRAFT_USAGE_EVENT, chargesTaxesPenaltyDto,
//                                token);
//
//                    }
//                } catch (Exception e) {
//                    log.error("Overdraft Create charges an taxes | Exception: ", e);
//                    // throw new InternalErrorException(" Error retreving charges and taxes : " +
//                    // e.getLocalizedMessage());
//                }
//
//                OverdraftContractModel savedOverdraftContractModel = overdraftContractRepository.save(overdraftContractModel);
//
//                // create overdraft session
//                OverdraftSessionModel overdraftSessionModel = new OverdraftSessionModel();
//                overdraftSessionModel.setStatus(ACTIVE);
//                overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//                overdraftSessionModel.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//                overdraftSessionModel.setOverdraftId(savedOverdraftContractModel.getId());
//                overdraftSessionModel.setPrincipal(BigDecimal.ZERO);
//                overdraftSessionModel.setAccruedInterest(BigDecimal.ZERO);
//                overdraftSessionModel.setTaxesAndCharges(BigDecimal.ZERO);
//                overdraftSessionModel.setInterestPaid(BigDecimal.ZERO);
//                overdraftSessionModel.setPrincipalPaid(BigDecimal.ZERO);
//                overdraftSessionModel.setTaxesAndChargesPaid(BigDecimal.ZERO);
//                overdraftSessionModel.setPenalty(BigDecimal.ZERO);
//                overdraftSessionModel.setPenaltyPaid(BigDecimal.ZERO);
//                overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//
//                BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(savedOverdraftContractModel.getDueDateDurationValue(),
//                        savedOverdraftContractModel.getDueDateDuration());
//                overdraftSessionModel.setDueDate(LocalDate.now().plusDays(dayDiff.longValue()));
//                overdraftSessionRepository.save(overdraftSessionModel);
//
//                return savedOverdraftContractModel;
//
//            } else {
//                // reverse journal transaction
//                throw new InternalErrorException(
//                        "An error occurred while updating account. Kindly contact systems administrato");
//            }
//
//        } catch (Exception e) {
//            log.error("Overdraft Create | Exception: ", e);
//            throw new InternalErrorException(" Error updating account : " + e.getLocalizedMessage());
//        }
//    }
//
//    public void UpdateOverdraftContract(@Valid OverdraftContractDto overdraftContractDto, UUID overdraftId) {
//
//        Optional<OverdraftContractModel> overdraftContractModel = overdraftContractRepository.findById(overdraftId);
//
//        if (overdraftContractModel.isPresent()) {
//
//            // Fetch account details from CAMS
//            try {
//                updateCamsOverDraftLimit(overdraftContractDto, overdraftContractModel.get());
//            } catch (Exception e) {
//                log.error("Overdraft Update | Exception: ", e);
//                throw new InternalErrorException(" Error updating CAMS overdraft limit: " + e.getLocalizedMessage());
//            }
//
//            OverdraftContractModel overdraftContract = overdraftContractModel.get();
//
//            overdraftContract.setInterestRate(overdraftContractDto.getInterestRate());
//            overdraftContract.setDueDateDuration(overdraftContractDto.getTenorPeriod());
//
//            if (overdraftContractDto.getOverdraftLimit() != null) {
//                overdraftContract.setMaxPrincipalLimit(overdraftContractDto.getOverdraftLimit());
//            }
//
//            // let's re-activate every modified overdraft contract automatically, seems the manual reactivation end-point is not being used
//            if (!OverdraftContractStatus.ACTIVE.equals(overdraftContract.getStatus())) {
//                BigDecimal currentOverDrawnBalance = getAccountOverdraftBalance(overdraftContract);
//
//                overdraftContract.setStatus(OverdraftContractStatus.ACTIVE);
//
//                Optional<OverdraftSessionModel> overdraftSessionOpt = overdraftSessionRepository.findTop1ByOverdraftIdOrderByDateCreatedDesc(overdraftContract.getId());
//
//                if (overdraftSessionOpt.isPresent() && overdraftSessionOpt.get().getStatus().equals("ACTIVE")) {
//
//                    expireOldAndCreateNewOverdraftSession(overdraftContract, overdraftSessionOpt.get(), LocalDate.now());
//
//                } else { //Create new overdraft session now if none is active at the moment
//                    // create overdraft session
//                    OverdraftSessionModel overdraftSessionModel = new OverdraftSessionModel();
//                    overdraftSessionModel.setStatus(ACTIVE);
//                    overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//                    overdraftSessionModel.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//                    overdraftSessionModel.setOverdraftId(overdraftContract.getId());
//                    overdraftSessionModel.setPrincipal(currentOverDrawnBalance);
//                    overdraftSessionModel.setAccruedInterest(BigDecimal.ZERO);
//                    overdraftSessionModel.setTaxesAndCharges(BigDecimal.ZERO);
//                    overdraftSessionModel.setInterestPaid(BigDecimal.ZERO);
//                    overdraftSessionModel.setPrincipalPaid(BigDecimal.ZERO);
//                    overdraftSessionModel.setTaxesAndChargesPaid(BigDecimal.ZERO);
//                    overdraftSessionModel.setPenalty(BigDecimal.ZERO);
//                    overdraftSessionModel.setPenaltyPaid(BigDecimal.ZERO);
//                    overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//
//                    BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(overdraftContract.getDueDateDurationValue(),
//                            overdraftContract.getDueDateDuration());
//                    overdraftSessionModel.setDueDate(LocalDate.now().plusDays(dayDiff.longValue()));
//                    overdraftSessionRepository.save(overdraftSessionModel);
//                }
//
//            } else if (overdraftContractDto.getStatus() != null) {
//                overdraftContract.setStatus(overdraftContractDto.getStatus());
//            }
//
//            overdraftContract.setDueDateDurationValue(overdraftContractDto.getTenor());
//            overdraftContract.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//            overdraftContract.setInitiatedById(overdraftContractDto.getInitiatedById());
//            overdraftContract.setInitiatedByName(overdraftContractDto.getInitiatedByName());
//            overdraftContract.setApprovedById(overdraftContractDto.getApprovedById());
//            overdraftContract.setApprovedByName(overdraftContractDto.getApprovedByName());
//            overdraftContract.setDueDateDuration(overdraftContractDto.getTenorPeriod());
//            overdraftContract.setDueDateDurationValue(overdraftContractDto.getTenor());
//            overdraftContract.setExpiryDate(overdraftContractDto.getExpiryDate());
//            overdraftContract.setPenalRate(overdraftContractDto.getPenalRate());
//            overdraftContract.setInterestRate(
//                    null != overdraftContractDto.getInterestRate() && !overdraftContractDto.getInterestRate().toString().isEmpty() ? overdraftContractDto.getInterestRate()
//                    : overdraftContract.getInterestRate());
//            overdraftContract.setOverdraftRolloverSpecification(overdraftContractDto.getRolloverSpecification());
//
//            // calculating charges and taxes for overdraft modification
//            if (overdraftContractDto.getCharges() != null && overdraftContractDto.getCharges().getCharges() != null) {
//                overdraftContractDto.getCharges().getCharges().forEach(charge -> {
//
//                    if (charge.getAccountingEventType().equals(AccountEventEnum.OverdraftMapping)) {
//                        BigDecimal chargeAmount = BigDecimal.ZERO;
//
//                        if (charge.getChargeValue() != null && !charge.getChargeValue().isEmpty() && charge
//                                .getChargeValue().get(0).getCharge_amount_type().equals(ChargeType.PERCENTAGE)) {
//
//                            //Validate percentage charge is between 0.1 - 100
//                            BigDecimal chargeRate = charge.getChargeValue().get(0).getCharge_amount();
//
//                            if (chargeRate.compareTo(BigDecimal.valueOf(0.1)) < 0 && chargeRate.compareTo(BigDecimal.valueOf(100)) > 0) {
//                                throw new InternalErrorException(String.format("Invalid overdraft percentage charge rate %.2f provided", chargeRate));
//                            }
//
//                            chargeAmount = overdraftContract.getMaxPrincipalLimit().multiply(
//                                    chargeRate.divide(new BigDecimal(100), 2, RoundingMode.HALF_DOWN));
//                        } else if (charge.getChargeValue() != null && !charge.getChargeValue().isEmpty()
//                                && charge.getChargeValue().get(0).getCharge_amount_type().equals(ChargeType.FIXED)) {
//                            chargeAmount = charge.getChargeValue().get(0).getCharge_amount();
//                        }
//
//                        try {
//                            if (charge.getImpactedLedgers() != null && !charge.getImpactedLedgers().isEmpty()
//                                    && chargeAmount.compareTo(BigDecimal.ZERO) > 0) {
//                                postJournalMappingCharges(overdraftContract, chargeAmount,
//                                        charge.getImpactedLedgers().get(0).getLedgerCode());
//                            }
//                        } catch (Exception e) {
//                            log.error("Overdraft Create | Exception: ", e);
//                            throw new InternalErrorException(
//                                    " Error posting journal for overdraft contract mapping (Charges): "
//                                    + e.getLocalizedMessage());
//                        }
//
//                        // get charge for tax
//                        try {
//                            if (charge.getChargeApplicableTaxArray() != null
//                                    && !charge.getChargeApplicableTaxArray().isEmpty()) {
//                                for (ChargeApplicableTaxDto tax : charge.getChargeApplicableTaxArray()) {
//                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(
//                                            tax.getTaxId().toString(),
//                                            CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));
//
//                                    postJournalMappingTaxes(overdraftContract, taxResponseBodyDto,
//                                            CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken()), chargeAmount);
//
//                                }
//                            }
//                        } catch (Exception e) {
//                            log.error("Overdraft Create | Exception: ", e);
//                            throw new InternalErrorException(
//                                    " Error posting journal for overdraft contract mapping (Taxes): "
//                                    + e.getLocalizedMessage());
//                        }
//
//                    }
//
//                });
//            }
//
//            overdraftContractRepository.save(overdraftContract);
//
//        } else {
//            throw new InternalErrorException("Overdraft contract not found");
//        }
//
//    }
//
//    public void updateOverdraftInterestRate(BigDecimal interestRate, UUID overdraftId){
//        Optional<OverdraftContractModel> overdraftContractModel = overdraftContractRepository.findById(overdraftId);
//
//        if(overdraftContractModel.isPresent()){
//            try{
//                OverdraftContractModel overdraftContract = overdraftContractModel.get();
//                overdraftContract.setInterestRate(interestRate);
//                overdraftContractRepository.save(overdraftContract);
//            }catch (Exception e){
//                log.error("Overdraft interest rate Update | Exception: ", e);
//                throw new InternalErrorException(" Error updating overdraft interest rate: " + e.getLocalizedMessage());
//            }
//
//        }else {
//            throw new InternalErrorException("Overdraft contract not found");
//        }
//
//
//    }
//
//    public void cancelOverdraftContract(UUID accountUUID) {
//
//        OverdraftContractModel overdraftContractModel;
//
//        try {
//            List<OverdraftContractModel> results = overdraftContractRepository
//                    .findByAccountUUIDAndStatusIn(accountUUID,
//                            List.of(OverdraftContractStatus.ACTIVE, OverdraftContractStatus.INACTIVE));
//
//            overdraftContractModel = !results.isEmpty() ? results.get(0) : null;
//
//            if (overdraftContractModel == null) {
//                throw new NotFoundException("Overdraft contract not found");
//            }
//
//            ResponseEntity<AccountRetrieverResponseDto> accountRetrieverResponseDtoResponse = accountRetrieverClient
//                    .fetchAccountDetails(String.valueOf(overdraftContractModel.getAccountNumber()),
//                            CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));
//            if (accountRetrieverResponseDtoResponse.getBody() == null
//                    || accountRetrieverResponseDtoResponse.getBody().getValue() == null) {
//
//                log.error("cancelOverdraftContract | Account number {} not found!", accountUUID);
//                throw new NotFoundException(
//                        String.format("Overdraft cancellation failed. Account number %s not be found", accountUUID));
//            }
//            AccountRetrieverResponseDto.AccountValue accountValue = accountRetrieverResponseDtoResponse.getBody()
//                    .getValue();
//
//            //get actual overdrawn balance of account to compare with overdraft contract limit
//            // BigDecimal currentOverDrawnBalance = getAccountOverdraftBalance(overdraftContractModel);
//            // if (currentOverDrawnBalance.compareTo(BigDecimal.ZERO) > 0) {
//            //     log.error(
//            //             "cancelOverdraftContract | Overdraft cancellation failed. Overdraft contract {} has outstanding balance",
//            //             accountUUID);
//            //     throw new OutstandingBalanceException(String.format("Overdraft contract has outstanding balance: %.2f", currentOverDrawnBalance));
//            // }
//
//            // get active overdraft session and post interest + penalty repayment
//            OverdraftSessionModel overdraftSessionModel = overdraftSessionRepository
//                    .findTop1ByOverdraftIdAndStatusOrderByDateCreatedDesc(overdraftContractModel.getId(), ACTIVE).orElse(null);
//
//            if (overdraftSessionModel != null) {
//                BigDecimal interest = overdraftSessionModel.getAccruedInterest() != null ? overdraftSessionModel.getAccruedInterest() : BigDecimal.ZERO;
//                BigDecimal penalty = overdraftSessionModel.getPenalty() != null ? overdraftSessionModel.getPenalty() : BigDecimal.ZERO;
//
//                // if (accountValue.getAvailableBalance().compareTo(interest.add(penalty)) < 0) {
//                //     log.error("cancelOverdraftContract | Overdraft cancellation failed. Customer account {} is not sufficiently funded to cover interest charges",
//                //             accountUUID);
//                //     throw new OutstandingBalanceException(String.format("customer account is not sufficiently funded to cover outstanding overdraft interest: %.2f and penalty charges: %.2f", interest, penalty));
//
//                // }
//
//                if (interest.compareTo(BigDecimal.ZERO) > 0) {
//                    try {
//                        postJournalInterestRepayment(overdraftContractModel, interest, LocalDate.now());
//                    } catch (Exception e) {
//                        log.error("Overdraft Cancel | Exception: ", e);
//                        throw new InternalErrorException(
//                                " Error posting journal for overdraft contract interest repayment: "
//                                + e.getLocalizedMessage());
//                    }
//                }
//
//                if (penalty.compareTo(BigDecimal.ZERO) > 0) {
//                    try {
//                        postJournalPenaltyRepayment(overdraftContractModel, penalty, LocalDate.now());
//                    } catch (Exception e) {
//                        log.error("Overdraft Cancel | Exception: ", e);
//                        throw new InternalErrorException(
//                                " Error posting journal for overdraft contract penalty repayment: "
//                                + e.getLocalizedMessage());
//                    }
//
//                }
//            }
//
//        } catch (Exception exception) {
//            log.error("cancelOverdraftContract | Exception {}", exception.getLocalizedMessage());
//            throw new InternalErrorException(
//                    "An exception occurred while cancelling overdraft on this account this account: Exception" + exception.getLocalizedMessage());
//        }
//
//        overdraftContractModel.setStatus(OverdraftContractStatus.CLOSED);
//        overdraftContractModel.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//        overdraftContractModel.setExpiryDate(LocalDate.now());
////        overdraftContractModel.setMinPrincipalLimit(BigDecimal.ZERO);
////        overdraftContractModel.setMaxPrincipalLimit(BigDecimal.ZERO);
//        // overdraftContractRepository.save(overdraftContractModel);
//
//        // update account overdraft limit to zero to prevent further withdrawals
//        ExpireOverdraftRequestDto expireOverdraftRequestDto = ExpireOverdraftRequestDto.builder()
//                .accountNo(overdraftContractModel.getAccountNumber())
//                .build();
//
//        try {
//
//            ResponseEntity<ExpireOverdraftResponseDto> response = accountManagementClient
//                    .expireOverdraft(expireOverdraftRequestDto,
//                            CommonUtil.prependBearerToAccessToken(CommonUtil.getCurrentUserToken()));
//
//            if (response.getStatusCode().is2xxSuccessful()) { // cancel overdraft contract if account update is
//                // successful
//                overdraftContractRepository.save(overdraftContractModel);
//            } else {
//                throw new InternalErrorException(
//                        "An error occurred while updating account. Kindly contact systems administrator");
//            }
//
//        } catch (Exception e) {
//            log.error("Overdraft Cancel | Exception: ", e);
//            throw new InternalErrorException(" Error cancelling overdraft contract : "
//                    + e.getLocalizedMessage());
//        }
//
//    }
//
//    @SuppressWarnings("unchecked")
//    public Page<OverdraftContractModel> getOverdraftContracts(Pageable pageable, String accountNumber,
//            String approvedBy, String initiatedBy) {
//        boolean isApprovedByMe = approvedBy.equals("ME");
//        boolean isInitiatedByMe = initiatedBy.equals("ME");
//
//        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
//
//        Specification<OverdraftContractModel> spec = Specification.where(null);
//        String filterBranch;
//        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
//
//        if (StringUtils.isNotBlank(accountNumber)) {
//            spec = spec.and(
//                    (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("accountNumber"), accountNumber));
//
//            return overdraftContractRepository.findAll(spec, pageable);
//
//        } else if (isApprovedByMe) {
//            return (Page<OverdraftContractModel>) overdraftContractRepository
//                    .findAllByApprovedById(userProfileDto.getId(), pageable);
//        } else if (isInitiatedByMe) {
//            return (Page<OverdraftContractModel>) overdraftContractRepository
//                    .findAllByInitiatedById(userProfileDto.getId(), pageable);
//        } else {
//            return (Page<OverdraftContractModel>) overdraftContractRepository.findAll(pageable);
//        }
//    }
//
//    public OverdraftContractModel getOverdraftContract(UUID accountUUID, OverdraftContractStatus status) {
//        return overdraftContractRepository.findByAccountUUIDAndStatus(accountUUID, status).orElse(null);
//    }
//
//    public OverdraftContractModel getOverdraftContractWithStatusIn(UUID accountUUID,
//            List<OverdraftContractStatus> statuses) {
//        List<OverdraftContractModel> results = overdraftContractRepository.findByAccountUUIDAndStatusIn(accountUUID,
//                statuses);
//
//        return !results.isEmpty() ? results.get(0) : null;
//    }
//
//    public OverdraftContractModel getLatestOverdraftContract(UUID accountUUID) {
//        List<OverdraftContractModel> results = overdraftContractRepository.findByAccountUUIDOrderByDateUpdatedDesc(accountUUID);
//
//        return !results.isEmpty() ? results.get(0) : null;
//    }
//
//    public List<OverdraftTransactionModel> getOverdraftTransactions(UUID OverdraftSessionId) {
//        return (List<OverdraftTransactionModel>) overdraftTransactionRepository
//                .findByOverdraftSessionId(OverdraftSessionId);
//    }
//
//    public OverDraftTransactionResponseDto getOverdraftTransactionsByContract(UUID OverdraftContractId,
//            LocalDateTime startDate, LocalDateTime endDate) {
//
//        List<OverdraftTransactionModel> overdraftTransactions = overdraftTransactionRepository
//                .findByOverdraftContractId(OverdraftContractId, startDate, endDate);
//
//        OverDraftTransactionResponseDto overDraftTransactionResponseDto = new OverDraftTransactionResponseDto();
//        overDraftTransactionResponseDto.setTotalTransactionCount(overdraftTransactions.size());
//        overDraftTransactionResponseDto.setTotalTransactionVolume(BigDecimal.ZERO);
//        overDraftTransactionResponseDto.setTotalWithdrawals(BigDecimal.ZERO);
//        overDraftTransactionResponseDto.setTotalDeposits(BigDecimal.ZERO);
//
//        overdraftTransactions.forEach(overdraftTransactionModel -> {
//            overDraftTransactionResponseDto.setTotalTransactionVolume(overDraftTransactionResponseDto
//                    .getTotalTransactionVolume().add(overdraftTransactionModel.getValue()));
//            if (overdraftTransactionModel.getTransactionType().equals(OverdraftTransactionTypeEnum.Withdrawal)) {
//                overDraftTransactionResponseDto.setTotalWithdrawals(overDraftTransactionResponseDto
//                        .getTotalWithdrawals().add(overdraftTransactionModel.getValue()));
//            } else {
//                overDraftTransactionResponseDto.setTotalDeposits(
//                        overDraftTransactionResponseDto.getTotalDeposits().add(overdraftTransactionModel.getValue()));
//            }
//        });
//
//        overDraftTransactionResponseDto.setTransactions(overdraftTransactions);
//
//        return overDraftTransactionResponseDto;
//    }
//
//    public List<OverdraftContractModel> getOverdraftContractsPerCustomer(UUID CustomerID, Pageable pageable) {
//        return overdraftContractRepository.findAllByCustomerId(CustomerID, pageable);
//    }
//
//    public List<OverdraftSessionModel> getOverdraftSessionPreOverdraft(UUID OverdraftId) {
//        return overdraftSessionRepository.findAllByOverdraftId(OverdraftId);
//    }
//
//    public RecordDashboardSummaryDto getOverdraftDashboard() {
//        RecordDashboardSummaryDto recordDashboardSummaryDto = new RecordDashboardSummaryDto();
//        recordDashboardSummaryDto.setAll(overdraftContractRepository.count());
//        recordDashboardSummaryDto.setApproved(overdraftContractRepository.count());
//        recordDashboardSummaryDto
//                .setPerforming(overdraftContractRepository.countByStatus(OverdraftContractStatus.ACTIVE));
//        recordDashboardSummaryDto.setNonPerforming(overdraftContractRepository.countByStatus(OverdraftContractStatus.INACTIVE));
//        recordDashboardSummaryDto.setClosed(overdraftContractRepository.countByStatus(OverdraftContractStatus.CLOSED));
//        return recordDashboardSummaryDto;
//    }
//
//    public OverdraftSessionModel registerOverdraftTransaction(OverdraftTransactionDto newOverdraftTransaction) {
//
//        final String overdraftContractId = newOverdraftTransaction.getAccountNumber();
//        List<OverdraftContractModel> overdraftContractPromise = overdraftContractRepository
//                .findByAccountNumberOrderByDateUpdatedDesc(overdraftContractId);
//
//        if (!overdraftContractPromise.isEmpty()) {
//
//            OverdraftContractModel overdraftContract = overdraftContractPromise.get(0);
//
//            if ((OverdraftContractStatus.CLOSED.equals(overdraftContract.getStatus())
//                    || OverdraftContractStatus.EXPIRED.equals(overdraftContract.getStatus())) && !newOverdraftTransaction.getTransactionType().toString().equals("Capitalization")) {
//                throw new InsufficientFundsException("Overdraft contract is invalid");
//            } else if (OverdraftContractStatus.INACTIVE.equals(overdraftContract.getStatus()) && newOverdraftTransaction.getTransactionType().toString().equals("Withdrawal")) {
//                overdraftContract.setStatus(OverdraftContractStatus.ACTIVE);
//                overdraftContractRepository.save(overdraftContract);
//            }
//
//            Optional<OverdraftSessionModel> overdraftSessionPromise = overdraftSessionRepository
//                    .findTop1ByOverdraftIdAndStatusOrderByDateCreatedDesc(overdraftContract.getId(), ACTIVE);
//
//            switch (newOverdraftTransaction.getTransactionType().toString()) {
//                case "Withdrawal", "Capitalization" -> {
//                    if (overdraftSessionPromise.isPresent()) {
//                        OverdraftSessionModel currentOverdraftSession = overdraftSessionPromise.get();
//
//                        log.info("Overdraft Session getMaxPrincipalimit: {}", overdraftContract.getMaxPrincipalLimit());
//                        log.info("Overdraft Session getPrincipal: {}", currentOverdraftSession.getPrincipal());
//
//                        overdraftContract.setTotalPrincipal(
//                                overdraftContract.getTotalPrincipal().add(newOverdraftTransaction.getAmount()));
//
//                        currentOverdraftSession
//                                .setPrincipal(
//                                        currentOverdraftSession.getPrincipal().add(newOverdraftTransaction.getAmount()));
//                        currentOverdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//                        // Why are we extending the due date after every withdrawal trasaction?
//                        // BigDecimal dayDiff =
//                        // CommonUtil.getTotalNumberOfDays(overdraftContract.getDueDateDurationValue(),
//                        // overdraftContract.getDueDateDuration());
//                        // currentOverdraftSession.setDueDate(LocalDate.now().plusDays(dayDiff.longValue()));
//
//                        OverdraftTransactionModel overdraftTransactionModel = new OverdraftTransactionModel();
//                        overdraftTransactionModel.setOverdraftSessionId(currentOverdraftSession.getId());
//                        overdraftTransactionModel.setOverdraftContractId(overdraftContract.getId());
//                        overdraftTransactionModel.setValue(newOverdraftTransaction.getAmount());
//                        overdraftTransactionModel.setTransactionType(newOverdraftTransaction.getTransactionType());
//                        overdraftTransactionModel.setNarration(newOverdraftTransaction.getNarration());
//                        overdraftTransactionModel.setTransactionId(newOverdraftTransaction.getTransactionId());
//                        overdraftTransactionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//                        overdraftTransactionModel.setPrincipalBalance(
//                                overdraftContract.getTotalPrincipal().add(newOverdraftTransaction.getAmount()));
//
//                        try {
//                            // post journal entry for overdraft mapping
//                            postJournalWithdrawal(overdraftContract, newOverdraftTransaction.getAmount());
//                        } catch (Exception e) {
//                            log.error("Overdraft Create | Exception: ", e);
//                            throw new InternalErrorException(
//                                    " Error posting journal for overdraft contract Withdrawal: " + e.getLocalizedMessage());
//                        }
//
//                        overdraftContractRepository.save(overdraftContract);
//                        overdraftTransactionRepository.save(overdraftTransactionModel);
//                        return overdraftSessionRepository.save(currentOverdraftSession);
//
//                    } else {
//
//                        OverdraftSessionModel overdraftSessionModel = new OverdraftSessionModel();
//                        overdraftSessionModel.setOverdraftId(overdraftContract.getId());
//                        overdraftSessionModel.setPrincipal(newOverdraftTransaction.getAmount());
//                        overdraftSessionModel.setAccruedInterest(BigDecimal.ZERO);
//                        overdraftSessionModel.setTaxesAndCharges(BigDecimal.ZERO);
//                        overdraftSessionModel.setInterestPaid(BigDecimal.ZERO);
//                        overdraftSessionModel.setPrincipalPaid(BigDecimal.ZERO);
//                        overdraftSessionModel.setTaxesAndChargesPaid(BigDecimal.ZERO);
//                        overdraftSessionModel.setPenalty(BigDecimal.ZERO);
//                        overdraftSessionModel.setPenaltyPaid(BigDecimal.ZERO);
//                        overdraftSessionModel.setStatus(ACTIVE);
//                        overdraftSessionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//
//                        BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(overdraftContract.getDueDateDurationValue(),
//                                overdraftContract.getDueDateDuration());
//
//                        overdraftSessionModel.setDueDate(LocalDate.now().plusDays(dayDiff.longValue()));
//
//                        try {
//                            // post journal entry for overdraft mapping
//                            postJournalWithdrawal(overdraftContract, newOverdraftTransaction.getAmount());
//                        } catch (Exception e) {
//                            log.error("Overdraft Create | Exception: ", e);
//                            throw new InternalErrorException(
//                                    " Error posting journal for overdraft contract withdrawal: " + e.getLocalizedMessage());
//                        }
//
//                        OverdraftSessionModel savedOverdraftSessionModel = overdraftSessionRepository
//                                .save(overdraftSessionModel);
//
//                        OverdraftTransactionModel overdraftTransactionModel = new OverdraftTransactionModel();
//                        overdraftTransactionModel.setOverdraftSessionId(savedOverdraftSessionModel.getId());
//                        overdraftTransactionModel.setOverdraftContractId(overdraftContract.getId());
//                        overdraftTransactionModel.setValue(newOverdraftTransaction.getAmount());
//                        overdraftTransactionModel.setTransactionType(newOverdraftTransaction.getTransactionType());
//                        overdraftTransactionModel.setTransactionId(newOverdraftTransaction.getTransactionId());
//                        overdraftTransactionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//                        overdraftTransactionModel.setNarration(newOverdraftTransaction.getNarration());
//                        overdraftTransactionModel.setPrincipalBalance(newOverdraftTransaction.getAmount());
//                        overdraftTransactionRepository.save(overdraftTransactionModel);
//
//                        overdraftContract.setTotalPrincipal(
//                                overdraftContract.getTotalPrincipal().add(newOverdraftTransaction.getAmount()));
//                        overdraftContractRepository.save(overdraftContract);
//                        return savedOverdraftSessionModel;
//                    }
//                }
//                case "Repayment" -> {
//                    if (overdraftSessionPromise.isEmpty()) {
//                        throw new InsufficientFundsException("No Overdraft session found for repayment");
//                    }
//
//                    OverdraftSessionModel overdraftSession = overdraftSessionPromise.get();
//
//                    BigDecimal outstandingPaidAmount = newOverdraftTransaction.getAmount();
//                    OverdraftTransactionModel overdraftTransactionModel = new OverdraftTransactionModel();
//
//                    // collect principal
//                    if (overdraftSession.getPrincipal().compareTo(BigDecimal.ZERO) > 0
//                            && outstandingPaidAmount.compareTo(BigDecimal.ZERO) > 0) {
//                        if (overdraftSession.getPrincipal().compareTo(outstandingPaidAmount) >= 0) {
//
//                            try {
//                                // post journal entry for overdraft mapping
//                                postPrincipalRepaymentEventJournal(overdraftContract, outstandingPaidAmount);
//                            } catch (Exception e) {
//                                log.error("Overdraft Session | Exception: ", e);
//                                throw new InternalErrorException(
//                                        " Error posting journal for overdraft contract principal: "
//                                        + e.getLocalizedMessage());
//                            }
//
//                            overdraftSession.setPrincipal(overdraftSession.getPrincipal().subtract(outstandingPaidAmount));
//                            overdraftTransactionModel.setValue(outstandingPaidAmount);
//                            overdraftTransactionModel.setTransactionType(OverdraftTransactionTypeEnum.PrincipalRepayment);
//                            overdraftTransactionModel
//                                    .setPrincipalBalance(overdraftSession.getPrincipal().subtract(outstandingPaidAmount));
//                            outstandingPaidAmount = BigDecimal.ZERO;
//                        } else {
//                            try {
//                                // post journal entry for overdraft mapping
//                                postPrincipalRepaymentEventJournal(overdraftContract, overdraftSession.getPrincipal());
//                            } catch (Exception e) {
//                                log.error("Overdraft Session | Exception: ", e);
//                                throw new InternalErrorException(
//                                        " Error posting journal for overdraft contract Principal: "
//                                        + e.getLocalizedMessage());
//                            }
//
//                            overdraftTransactionModel.setValue(overdraftSession.getPrincipal());
//                            overdraftTransactionModel.setTransactionType(OverdraftTransactionTypeEnum.PrincipalRepayment);
//                            outstandingPaidAmount = outstandingPaidAmount.add(overdraftSession.getPrincipal());
//                            overdraftSession.setPrincipal(BigDecimal.ZERO);
//                            overdraftTransactionModel.setPrincipalBalance(BigDecimal.ZERO);
//                        }
//                    }
//
//                    overdraftSession.setDateUpdated(new Timestamp(System.currentTimeMillis()));
//
//                    overdraftTransactionModel.setOverdraftContractId(overdraftContract.getId());
//                    overdraftTransactionModel.setDateCreated(new Timestamp(System.currentTimeMillis()));
//                    overdraftTransactionModel.setOverdraftSessionId(overdraftSession.getId());
//                    overdraftTransactionModel.setTransactionType(newOverdraftTransaction.getTransactionType());
//                    overdraftTransactionModel.setTransactionId(newOverdraftTransaction.getTransactionId());
//                    overdraftTransactionModel.setNarration(newOverdraftTransaction.getNarration());
//
//                    overdraftTransactionRepository.save(overdraftTransactionModel);
//                    return overdraftSessionRepository.save(overdraftSession);
//                }
//                default ->
//                    throw new InsufficientFundsException("Invalid transaction type");
//            }
//        }
//
//        throw new InsufficientFundsException("Active Overdraft contract not found");
//    }
//
//    public void collectOverdraftCapitalization(OverdraftContractModel overdraftContract,
//            OverdraftSessionModel overdraftSession, LocalDate coreBankingDate) {
//        // collect penalties
//        if (overdraftSession.getPenalty().compareTo(BigDecimal.ZERO) > 0) {
//            try {
//                postJournalPenaltyRepayment(overdraftContract, overdraftSession.getPenalty(), coreBankingDate);
//            } catch (Exception e) {
//                log.error("Overdraft Session | Exception: ", e);
//                throw new InternalErrorException(
//                        " Error posting journal for overdraft contract Penalty : " + e.getLocalizedMessage());
//            }
//
//            overdraftSession.setPenaltyPaid(overdraftSession.getPenalty());
//            overdraftSession.setPenalty(BigDecimal.ZERO);
//
//            overdraftSession = overdraftSessionRepository.save(overdraftSession);
//
//        }
//
//        // collect interest
//        if (overdraftSession.getAccruedInterest().compareTo(BigDecimal.ZERO) > 0) {
//
//            try {
//                // post journal entry for overdraft mapping
//                postJournalInterestRepayment(overdraftContract, overdraftSession.getAccruedInterest(), coreBankingDate);
//            } catch (Exception e) {
//                log.error("Overdraft Session | Exception: ", e);
//                throw new InternalErrorException(
//                        " Error posting journal for overdraft contract Interest: " + e.getLocalizedMessage());
//            }
//
//            overdraftSession
//                    .setInterestPaid(overdraftSession.getInterestPaid().add(overdraftSession.getAccruedInterest()));
//            overdraftSession.setAccruedInterest(BigDecimal.ZERO);
//
//            overdraftSession = overdraftSessionRepository.save(overdraftSession);
//
//        }
//
//        BigDecimal currentOverDrawnBalance = getAccountOverdraftBalance(overdraftContract);
//
//        //If overdraft is expired and past rollover date, then after capitalization, we can close the session
//        if (coreBankingDate.isAfter(overdraftSession.getDueDate())
//                && CommonUtil.bigDecimalFuzzyCompare(currentOverDrawnBalance, BigDecimal.ZERO, BigDecimal.valueOf(0.01)) == 0) {
//            overdraftSession.setStatus("EXPIRED");
//
//            overdraftSessionRepository.save(overdraftSession);
//
//        }
//
//    }
//
//    public List<OverdraftSessionModel> getAllOverdraftSession(UUID accountUUID) {
//        return overdraftSessionRepository.findAllByOverdraftId(accountUUID);
//    }
//
//    public Optional<OverdraftSessionModel> getActiveOverdraftSession(UUID accountUUID) {
//        return overdraftSessionRepository.findTop1ByOverdraftIdOrderByDateCreatedDesc(accountUUID);
//    }
//
//    ///////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
//
//    private void postJournalMapping(OverdraftContractModel overdraft) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.OverdraftMapping);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Creation | Accounting entry not found :" + AccountEventEnum.OverdraftMapping);
//                return;
//            }
//
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(ledger.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Mapping - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(overdraft.getMaxPrincipalLimit())
//                            .build();
//                    debitEntries.add(debitEntry);
//                } else {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledger.getAccountNumber())
//                            .creditNarration(String.format("Overdraft Mapping - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(roundBigDecimalAmount(overdraft.getMaxPrincipalLimit()))
//                            .build();
//
//                    creditEntries.add(creditEntry);
//                }
//            });
//
//            if (debitEntries.isEmpty() || creditEntries.isEmpty() || debitEntries.size() != creditEntries.size()) {
//
//                log.error("Overdraft Mapping | Overdraft mapping Accounting event missing or not properly configured");
//                return;
//            }
//
//            //Disabling for now, the bank does not want the off balance sheet ledger entries
////            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
////                    .requestId(UUID.randomUUID().toString())
////                    .initiatedBy(SYSTEM_NAME)
////                    .approvedBy(SYSTEM_NAME)
////                    .transactionCategory(TRANSACTION_CATEGORY)
////                    .loanContractId(overdraft.getAccountNumber())
////                    .transactionSource(TRANSACTION_SOURCE)
////                    .transactionSubSource(TRANSACTION_SUBSOURCE)
////                    .initiatedByBranchCode(branchCode)
////                    .approvedByBranchCode(branchCode)
////                    .thirdPartySource(SYSTEM_NAME)
////                    .currencyCode(overdraft.getCurrency())
////                    .approvedDate(getUTCDateTimeStamp())
////                    .initiatedDate(getUTCDateTimeStamp())
////                    .valueDate(getUTCDateTimeStamp())
////                    .isFuture(false)
////                    .isCrossCurrency(false)
////                    .creditEntries(creditEntries)
////                    .debitEntries(debitEntries)
////                    .build();
////
////            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
////            log.info("Overdraft Creation | Overdraft mapping journal posted | ", response);
//        } catch (Exception e) {
//            log.error("Overdraft Creation | Overdraft mapping journal  | " + overdraft.getMaxPrincipalLimit() + " ", e);
//            throw e;
//        }
//    }
//
//    private void postJournalWithdrawal(OverdraftContractModel overdraft, BigDecimal amount) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.OverdraftUsage);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Creation | Accounting entry not found");
//                return;
//            }
//
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//
//                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(ledger.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Withdrawal - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    debitEntries.add(debitEntry);
//                } else {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledger.getAccountNumber())
//                            .creditNarration(String.format("Overdraft Withdrawal - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(amount)
//                            .build();
//
//                    creditEntries.add(creditEntry);
//                }
//            });
//
//            if (debitEntries.isEmpty() || creditEntries.isEmpty() || debitEntries.size() != creditEntries.size()) {
//
//                log.error("Overdraft Usage | Overdraft usage event not properly configured or missing");
//                return;
//            }
//            //Disabling for now, the bank does not want the off balance sheet ledger entries
////            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
////                    .requestId(UUID.randomUUID().toString())
////                    .initiatedBy(SYSTEM_NAME)
////                    .approvedBy(SYSTEM_NAME)
////                    .transactionCategory(TRANSACTION_CATEGORY)
////                    .loanContractId(overdraft.getAccountNumber())
////                    .transactionSource(TRANSACTION_SOURCE)
////                    .transactionSubSource(TRANSACTION_SUBSOURCE)
////                    .initiatedByBranchCode(branchCode)
////                    .approvedByBranchCode(branchCode)
////                    .thirdPartySource(SYSTEM_NAME)
////                    .currencyCode(overdraft.getCurrency())
////                    .approvedDate(getUTCDateTimeStamp())
////                    .initiatedDate(getUTCDateTimeStamp())
////                    .valueDate(getUTCDateTimeStamp())
////                    .isFuture(false)
////                    .isCrossCurrency(false)
////                    .creditEntries(creditEntries)
////                    .debitEntries(debitEntries)
////                    .build();
////
////            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            //       log.info("Overdraft Creation | Overdraft withdrawal journal posted | ", response);
//        } catch (Exception e) {
//            log.error("Overdraft Creation | Overdraft withdrawal journal  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//    private void postPrincipalRepaymentEventJournal(OverdraftContractModel overdraft, BigDecimal amount)
//            throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.PrincipalRepayment);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Repayment | Accounting entry not found");
//                return;
//            }
//
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//
//                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(ledger.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Principal Repayment - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    debitEntries.add(debitEntry);
//                } else {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledger.getAccountNumber())
//                            .creditNarration(String.format("Overdraft Principal Repayment - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    creditEntries.add(creditEntry);
//                }
//            });
//
//            if (debitEntries.isEmpty() || creditEntries.isEmpty() || debitEntries.size() != creditEntries.size()) {
//
//                log.error("Overdraft Repayment | Principal Repayment Accounting event not properly configured");
//                return;
//            }
//            //Disabling for now, the bank does not want the off balance sheet ledger entries
////            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
////                    .requestId(UUID.randomUUID().toString())
////                    .initiatedBy(SYSTEM_NAME)
////                    .approvedBy(SYSTEM_NAME)
////                    .transactionCategory(TRANSACTION_CATEGORY)
////                    .loanContractId(overdraft.getAccountNumber())
////                    .transactionSource(TRANSACTION_SOURCE)
////                    .transactionSubSource(TRANSACTION_SUBSOURCE)
////                    .initiatedByBranchCode(branchCode)
////                    .approvedByBranchCode(branchCode)
////                    .thirdPartySource(SYSTEM_NAME)
////                    .currencyCode(overdraft.getCurrency())
////                    .approvedDate(getUTCDateTimeStamp())
////                    .initiatedDate(getUTCDateTimeStamp())
////                    .valueDate(getUTCDateTimeStamp())
////                    .isFuture(false)
////                    .isCrossCurrency(false)
////                    .creditEntries(creditEntries)
////                    .debitEntries(debitEntries)
////                    .build();
////
////            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
////            log.info("Overdraft Principal Repayment | Overdraft repayment journal posted | ", response);
//
//        } catch (Exception e) {
//            log.error("Overdraft Principal Repayment | Overdraft repayment journal  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//    private void postJournalMappingCharges(OverdraftContractModel overdraft, BigDecimal amount, String creditlegder)
//            throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//            // get loan product accounting entry details
//
//            DebitEntries debitEntry = DebitEntries.builder()
//                    .debitAccountNumber(overdraft.getAccountNumber())
//                    .debitNarration(String.format(
//                            "Overdraft Mapping Charges Journal posting - Overdraft: %s - Overdraft Ref: %s",
//                            overdraft.getProductName(), overdraft.getAccountNumber()))
//                    .debitAmount(roundBigDecimalAmount(amount))
//                    .build();
//
//            debitEntries.add(debitEntry);
//
//            CreditEntries creditEntry = CreditEntries.builder()
//                    .creditAccountNumber(creditlegder)
//                    .creditNarration(String.format(
//                            "Overdraft Mapping Charges Journal posting - Overdraft: %s - Overdraft Ref: %s",
//                            overdraft.getProductName(), overdraft.getAccountNumber()))
//                    .creditAmount(roundBigDecimalAmount(amount))
//                    .build();
//
//            creditEntries.add(creditEntry);
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCode)
//                    .approvedByBranchCode(branchCode)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp())
//                    .initiatedDate(getUTCDateTimeStamp())
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Creation | Overdraft Mapping Charges Journal posted | ", response);
//
//        } catch (Exception e) {
//            log.error("Overdraft Creation | Overdraft Mapping Charges Journal posting  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//    private void postJournalMappingTaxes(OverdraftContractModel overdraft, TaxResponseBodyDto taxResponseBodyDto,
//            String accessToken, BigDecimal chargeAmount) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//
//            if (taxResponseBodyDto != null) {
//                BigDecimal totalPayableTax = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(
//                        taxResponseBodyDto.getData().getTax_values(), chargeAmount);
//
//                if (totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
//                    TransactionJournalDto.CreditEntries chargeCreditEntry = TransactionJournalDto.CreditEntries
//                            .builder()
//                            .creditAmount(roundBigDecimalAmount(totalPayableTax))
//                            .creditNarration(String.format(
//                                    "Overdraft Tax - %s - Product: %s - Account number: %s",
//                                    taxResponseBodyDto.getData().getName(), overdraft.getProductName(),
//                                    overdraft.getAccountNumber()))
//                            .creditAccountNumber(taxResponseBodyDto.getData()
//                                    .getTax_impacted_ledgers().get(0).getLedger_code())
//                            .build();
//
//                    creditEntries.add(chargeCreditEntry);
//
//                    TransactionJournalDto.DebitEntries chargeDebitEntry = TransactionJournalDto.DebitEntries
//                            .builder()
//                            .debitAmount(roundBigDecimalAmount(totalPayableTax))
//                            .debitNarration(String.format(
//                                    "Overdraft Tax - %s - Product: %s - Account number: %s",
//                                    taxResponseBodyDto.getData().getName(), overdraft.getProductName(),
//                                    overdraft.getAccountNumber()))
//                            .debitAccountNumber(overdraft.getAccountNumber())
//                            .build();
//
//                    debitEntries.add(chargeDebitEntry);
//                }
//            }
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCode)
//                    .approvedByBranchCode(branchCode)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp())
//                    .initiatedDate(getUTCDateTimeStamp())
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Tax | Overdraft tax journal posted | ", response);
//        } catch (Exception e) {
//            log.error("Overdraft Tax | Overdraft tax journal  | ", e);
//            // throw e;
//        }
//
//    }
//
//    private void postJournalInterestRepayment(OverdraftContractModel overdraft, BigDecimal amount, LocalDate coreBankingDate) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//
//            String recordBranchCode = commonUtil.getUserAndBranchCodeUsingOverDraftApprovedById(overdraft);
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.InterestAccrual);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Repayment | Accounting entry not found");
//                return;
//            }
//
//            final String[] recordBranchCodeHolder = { recordBranchCode };
//
//            // no need to check for the debit ledger cos debit is from the customers account
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//                Optional<String> accountNumberOpt = (recordBranchCodeHolder[0] == null) ? Optional.of(ledger.getAccountNumber()) : commonUtil.getAccountNumberFromAccountTable(ledger.getAccountNumber(), recordBranchCodeHolder[0]);
//                // Use the retrieved account number or fallback to ledger account number
//                String ledgerAccountNumber = accountNumberOpt.orElse(ledger.getAccountNumber());
//                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledgerAccountNumber)
//                            .creditNarration(String.format("Overdraft Interest Repayment - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    creditEntries.add(creditEntry);
//
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(overdraft.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Interest Repayment - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    debitEntries.add(debitEntry);
//                }
//            });
//
//            recordBranchCode = recordBranchCodeHolder[0] == null ? branchCode : recordBranchCodeHolder[0];
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(recordBranchCode)
//                    .approvedByBranchCode(recordBranchCode)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp())
//                    .initiatedDate(getUTCDateTimeStamp())
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Creation | Overdraft Interest Repayment journal posted | ", response);
//
//        } catch (Exception e) {
//            log.error("Overdraft Creation | Overdraft Interest Repayment journal  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//    private void postJournalInterestRepaymentOld(OverdraftContractModel overdraft, BigDecimal amount, LocalDate coreBankingDate) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//
//            String branchCodeOfApprover = commonUtil.getUserAndBranchCodeUsingOverDraftApprovedById(overdraft);
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.InterestRepayment);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Repayment | Accounting entry not found");
//                return;
//            }
//
//            final String[] recordBranchCodeHolder = { branchCodeOfApprover };
//
//            // no need to check for the debit ledger cos debit is from the customers account
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//                Optional<String> accountNumberOpt = (recordBranchCodeHolder[0] == null) ? Optional.of(ledger.getAccountNumber()) : commonUtil.getAccountNumberFromAccountTable(ledger.getAccountNumber(), recordBranchCodeHolder[0]);
//                // Use the retrieved account number or fallback to ledger account number
//                String ledgerAccountNumber = accountNumberOpt.orElse(ledger.getAccountNumber());
//                if (ledger.getType().equalsIgnoreCase("Credit")) {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledgerAccountNumber)
//                            .creditNarration(String.format("Overdraft Interest Repayment - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    creditEntries.add(creditEntry);
//
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(overdraft.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Interest Repayment - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    debitEntries.add(debitEntry);
//                }
//            });
//
//            branchCodeOfApprover = recordBranchCodeHolder[0] == null ? branchCode : recordBranchCodeHolder[0];
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCodeOfApprover)
//                    .approvedByBranchCode(branchCodeOfApprover)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp())
//                    .initiatedDate(getUTCDateTimeStamp())
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Creation | Overdraft Interest Repayment journal posted | ", response);
//
//        } catch (Exception e) {
//            log.error("Overdraft Creation | Overdraft Interest Repayment journal  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//
//    private void postJournalPenaltyRepaymentOld(OverdraftContractModel overdraft, BigDecimal amount, LocalDate coreBankingDate) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//
//            String branchCodeOfApprover = commonUtil.getUserAndBranchCodeUsingOverDraftApprovedById(overdraft);
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.PenaltyRepayment);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Repayment | Accounting entry not found");
//                return;
//            }
//
//            final String[] recordBranchCodeHolder = { branchCodeOfApprover };
//
//            // no need to check for the debit ledger cos debit is from the customers account
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//
//                Optional<String> accountNumberOpt = (recordBranchCodeHolder[0] == null) ? Optional.of(ledger.getAccountNumber()) : commonUtil.getAccountNumberFromAccountTable(ledger.getAccountNumber(), recordBranchCodeHolder[0]);
//                // Use the retrieved account number or fallback to ledger account number
//                String ledgerAccountNumber = accountNumberOpt.orElse(ledger.getAccountNumber());
//
//                if (ledger.getType().equalsIgnoreCase("Credit")) {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledgerAccountNumber)
//                            .creditNarration(String.format("Overdraft Penal Charges - Product: %s - Account number: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    creditEntries.add(creditEntry);
//
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(overdraft.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Penal Charges - Product: %s - Account number: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    debitEntries.add(debitEntry);
//                }
//            });
//
//            branchCodeOfApprover = recordBranchCodeHolder[0] == null ? branchCode : recordBranchCodeHolder[0];
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCodeOfApprover)
//                    .approvedByBranchCode(branchCodeOfApprover)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp(1))
//                    .initiatedDate(getUTCDateTimeStamp(1))
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Creation | Overdraft Penalty Repayment journal posted | ", response);
//
//        } catch (Exception e) {
//            log.error("Overdraft Creation | Overdraft Penalty Repayment journal  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//    private void postJournalPenaltyRepayment(OverdraftContractModel overdraft, BigDecimal amount, LocalDate coreBankingDate) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//
//            String branchCodeOfApprover = commonUtil.getUserAndBranchCodeUsingOverDraftApprovedById(overdraft);
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.PenaltyAccrual);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Repayment | Accounting entry not found");
//                return;
//            }
//
//            final String[] recordBranchCodeHolder = { branchCodeOfApprover };
//
//            // no need to check for the debit ledger cos debit is from the customers account
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//                Optional<String> accountNumberOpt = (recordBranchCodeHolder[0] == null) ? Optional.of(ledger.getAccountNumber()) : commonUtil.getAccountNumberFromAccountTable(ledger.getAccountNumber(), recordBranchCodeHolder[0]);
//                // Use the retrieved account number or fallback to ledger account number
//                String ledgerAccountNumber = accountNumberOpt.orElse(ledger.getAccountNumber());
//
//                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledgerAccountNumber)
//                            .creditNarration(String.format("Overdraft Penal Charges - Product: %s - Account number: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    creditEntries.add(creditEntry);
//
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(overdraft.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Penal Charges - Product: %s - Account number: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    debitEntries.add(debitEntry);
//                }
//            });
//
//            branchCodeOfApprover = recordBranchCodeHolder[0] == null ? branchCode : recordBranchCodeHolder[0];
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCodeOfApprover)
//                    .approvedByBranchCode(branchCodeOfApprover)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp(1))
//                    .initiatedDate(getUTCDateTimeStamp(1))
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Creation | Overdraft Penalty Repayment journal posted | ", response);
//
//        } catch (Exception e) {
//            log.error("Overdraft Creation | Overdraft Penalty Repayment journal  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//
//    private void postJournalInterestAccrual(OverdraftContractModel overdraft, BigDecimal amount) throws Exception {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//            // get loan product accounting entry details
//            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(overdraft.getProductId());
//            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
//                    productResponseDto.getResponseData().getAccountingEntries(),
//                    AccountEventEnum.InterestAccrual);
//
//            if (accountingEntry.isEmpty()) {
//                log.error("Overdraft Repayment | Accounting entry not found");
//                return;
//            }
//
//            accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
//                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                    DebitEntries debitEntry = DebitEntries.builder()
//                            .debitAccountNumber(ledger.getAccountNumber())
//                            .debitNarration(String.format("Overdraft Interest Accrual - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .debitAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    debitEntries.add(debitEntry);
//                } else {
//                    CreditEntries creditEntry = CreditEntries.builder()
//                            .creditAccountNumber(ledger.getAccountNumber())
//                            .creditNarration(String.format("Overdraft Interest Accrual - Loan: %s - Loan Ref: %s",
//                                    overdraft.getProductName(), overdraft.getAccountNumber()))
//                            .creditAmount(roundBigDecimalAmount(amount))
//                            .build();
//
//                    creditEntries.add(creditEntry);
//                }
//
//            });
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCode)
//                    .approvedByBranchCode(branchCode)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp())
//                    .initiatedDate(getUTCDateTimeStamp())
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Interest Accrual | Overdraft Interest journal posted | ", response);
//
//        } catch (Exception e) {
//            log.error("Overdraft Interest Accrual | Overdraft Interest journal  | " + amount + " ", e);
//            throw e;
//        }
//    }
//
//    public void manualReactivation(UUID overdraftId, String reactivationReason) {
//
//        Optional<OverdraftContractModel> overdraftContractPromise = overdraftContractRepository.findById(overdraftId);
//
//        if (overdraftContractPromise.isPresent()) {
//            OverdraftContractModel overdraftContract = overdraftContractPromise.get();
//
//            if (overdraftContract.getStatus().equals(OverdraftContractStatus.CLOSED)
//                    || overdraftContract.getStatus().equals(OverdraftContractStatus.EXPIRED)) {
//                overdraftContract.setStatus(OverdraftContractStatus.ACTIVE);
//                overdraftContract.setLastRolloverDate(LocalDateTime.now());
//                overdraftContract.setLastRolloverReason(reactivationReason);
//                overdraftContractRepository.save(overdraftContract);
//            } else {
//                throw new InternalErrorException("Overdraft contract is invalid");
//            }
//
//        } else {
//            throw new InternalErrorException("Overdraft contract not found");
//        }
//    }
//
//    private void applyChargeToOverdraft(OverdraftContractModel overdraft, String event,
//            Collection<ChargesTaxesPenaltyDto> chargesTaxesPenaltyDto, String accessToken) {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//            chargesTaxesPenaltyDto.stream()
//                    .filter((entry) -> entry.getEvent().equals(ChargeAndTaxApplicableType.Charges)
//                    && entry.getEvent().equalsIgnoreCase(event))
//                    .forEach((charge) -> {
//
//                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailRetriever.retrieveChargeDetails(
//                                charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
//
//                        if (chargeResponseBodyDto != null) {
//
//                            BigDecimal totalPayableCharge = loanDisbursementService.calculateTotalPayableChargesOnLoan(
//                                    chargeResponseBodyDto.getData().getCharge_value(),
//                                    overdraft.getMaxPrincipalLimit());
//
//                            if (totalPayableCharge.compareTo(BigDecimal.ZERO) > 0) {
//                                TransactionJournalDto.CreditEntries chargeCreditEntry = TransactionJournalDto.CreditEntries
//                                        .builder()
//                                        .creditAmount(roundBigDecimalAmount(totalPayableCharge))
//                                        .creditNarration(String.format(
//                                                "Overdraft Charge - %s - Product: %s - Account number: %s",
//                                                charge.getChargeName(), overdraft.getProductName(),
//                                                overdraft.getAccountNumber()))
//                                        .creditAccountNumber(chargeResponseBodyDto.getData()
//                                                .getCharge_impacted_ledgers().get(0).getLedger_code())
//                                        .build();
//
//                                creditEntries.add(chargeCreditEntry);
//
//                                TransactionJournalDto.DebitEntries chargeDebitEntry = TransactionJournalDto.DebitEntries
//                                        .builder()
//                                        .debitAmount(roundBigDecimalAmount(totalPayableCharge))
//                                        .debitNarration(String.format(
//                                                "Overdraft Charge - %s - Product: %s - Account number: %s",
//                                                charge.getChargeName(), overdraft.getProductName(),
//                                                overdraft.getAccountNumber()))
//                                        .debitAccountNumber(overdraft.getAccountNumber())
//                                        .build();
//
//                                debitEntries.add(chargeDebitEntry);
//                            }
//                        }
//                    });
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCode)
//                    .approvedByBranchCode(branchCode)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp())
//                    .initiatedDate(getUTCDateTimeStamp())
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Charges | Overdraft charge journal posted | ", response);
//        } catch (Exception e) {
//            log.error("Overdraft charges | Overdraft charges journal  | ", e);
//            // throw e;
//        }
//
//    }
//
//    private void applyTaxToOverdraft(OverdraftContractModel overdraft, String event,
//            Collection<ChargesTaxesPenaltyDto> chargesTaxesPenaltyDto, String accessToken) {
//
//        List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//        List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//        try {
//            chargesTaxesPenaltyDto.stream()
//                    .filter((entry) -> entry.getEvent().equals(ChargeAndTaxApplicableType.Taxes)
//                    && entry.getEvent().equalsIgnoreCase(event))
//                    .forEach((tax) -> {
//
//                        TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(),
//                                CommonUtil.prependBearerToAccessToken(accessToken));
//
//                        if (taxResponseBodyDto != null) {
//                            BigDecimal totalPayableTax = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(
//                                    taxResponseBodyDto.getData().getTax_values(), overdraft.getMaxPrincipalLimit());
//
//                            if (totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
//                                TransactionJournalDto.CreditEntries chargeCreditEntry = TransactionJournalDto.CreditEntries
//                                        .builder()
//                                        .creditAmount(roundBigDecimalAmount(totalPayableTax))
//                                        .creditNarration(String.format(
//                                                "Overdraft Tax - %s - Product: %s - Account number: %s",
//                                                tax.getChargeName(), overdraft.getProductName(),
//                                                overdraft.getAccountNumber()))
//                                        .creditAccountNumber(taxResponseBodyDto.getData()
//                                                .getTax_impacted_ledgers().get(0).getLedger_code())
//                                        .build();
//
//                                creditEntries.add(chargeCreditEntry);
//
//                                TransactionJournalDto.DebitEntries chargeDebitEntry = TransactionJournalDto.DebitEntries
//                                        .builder()
//                                        .debitAmount(roundBigDecimalAmount(totalPayableTax))
//                                        .debitNarration(String.format(
//                                                "Overdraft Tax - %s - Product: %s - Account number: %s",
//                                                tax.getChargeName(), overdraft.getProductName(),
//                                                overdraft.getAccountNumber()))
//                                        .debitAccountNumber(overdraft.getAccountNumber())
//                                        .build();
//
//                                debitEntries.add(chargeDebitEntry);
//                            }
//                        }
//                    });
//
//            TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
//                    .requestId(UUID.randomUUID().toString())
//                    .initiatedBy(SYSTEM_NAME)
//                    .approvedBy(SYSTEM_NAME)
//                    .transactionCategory(TRANSACTION_CATEGORY)
//                    .loanContractId(overdraft.getAccountNumber())
//                    .transactionSource(TRANSACTION_SOURCE)
//                    .transactionSubSource(TRANSACTION_SUBSOURCE)
//                    .initiatedByBranchCode(branchCode)
//                    .approvedByBranchCode(branchCode)
//                    .thirdPartySource(SYSTEM_NAME)
//                    .currencyCode(overdraft.getCurrency())
//                    .approvedDate(getUTCDateTimeStamp())
//                    .initiatedDate(getUTCDateTimeStamp())
//                    .valueDate(getUTCDateTimeStamp())
//                    .isFuture(false)
//                    .isCrossCurrency(false)
//                    .creditEntries(creditEntries)
//                    .debitEntries(debitEntries)
//                    .build();
//
//            JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//            log.info("Overdraft Tax | Overdraft tax journal posted | ", response);
//        } catch (Exception e) {
//            log.error("Overdraft Tax | Overdraft tax journal  | ", e);
//            // throw e;
//        }
//
//    }
//
//    private void updateCamsOverDraftLimit(OverdraftContractDto overdraftContractDto,
//            OverdraftContractModel overdraftContractModel) {
//
//        // Fetch account details from CAMS
//        BigDecimal newOverdraftLimitFromUpdateRequest = overdraftContractDto.getOverdraftLimit();
//
//        if (newOverdraftLimitFromUpdateRequest != null) {
//
//            AccountRetrieverResponseDto accountRetrieverResponseDto = commonUtil
//                    .fetchAccountDetails(overdraftContractDto.getAccountNumber());
//
//            BigDecimal oldOverdraftLimit = overdraftContractModel.getMaxPrincipalLimit() == null ? BigDecimal.ZERO
//                    : overdraftContractModel.getMaxPrincipalLimit();
//
//            // Check if the new overdraft limit is greater than the old overdraft limit
//            if (oldOverdraftLimit.compareTo(newOverdraftLimitFromUpdateRequest) > 0) {
//                BigDecimal currentOverDrawnBalance = getAccountOverdraftBalance(overdraftContractModel);
//
//                if (currentOverDrawnBalance.compareTo(newOverdraftLimitFromUpdateRequest) > 0) {
//                    throw new BadRequestException(String.format(
//                            "Cannot reduce overdraft limit to %.2f. Account has outstanding overdraft balance of %.2f",
//                            newOverdraftLimitFromUpdateRequest,
//                            currentOverDrawnBalance
//                    ));
//                }
//            }
//
//            try {
//                UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
//                // Update Account, to include overdraft
//                AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
//                accountUpdateRequestDto
//                        .setAccountUuid(accountRetrieverResponseDto.getValue().getAccountUUID().toString());
//                accountUpdateRequestDto.setLedgerDescription("Overdraft Contract Modification");
//                accountUpdateRequestDto
//                        .setApprovedBy(userProfileDto.getFirstname() + " " + userProfileDto.getLastname());
//                accountUpdateRequestDto.setOverdraftLimit(newOverdraftLimitFromUpdateRequest);
//
//                // token = CommonUtil.prependBearerToAccessToken(token);
//                log.info("Overdraft Modification | Account Update Request: {}",
//                        objectMapper.writeValueAsString(accountUpdateRequestDto));
//                ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
//                        .updateAccount(accountUpdateRequestDto, CommonUtil.getCurrentUserToken());
//
//                log.info("Overdraft Modification | Account Update Response: {}", response);
//
//            } catch (HttpClientErrorException e) {
//                throw new AccountOperationException("Client error when updating account details: " + e.getMessage(),
//                        HttpStatus.BAD_REQUEST);
//            } catch (HttpServerErrorException e) {
//                throw new AccountOperationException("Server error when updating account details: " + e.getMessage(),
//                        HttpStatus.INTERNAL_SERVER_ERROR);
//            } catch (ResourceAccessException e) {
//                throw new AccountOperationException("Network error when updating account details " + e.getMessage(),
//                        HttpStatus.SERVICE_UNAVAILABLE);
//            } catch (Exception e) {
//                throw new AccountOperationException("An unexpected error occurred: " + e.getMessage(),
//                        HttpStatus.INTERNAL_SERVER_ERROR);
//            }
//        }
//
//    }
//
//    public OverdraftSessionModel expireOldAndCreateNewOverdraftSession(OverdraftContractModel overdraftContract, OverdraftSessionModel overdraftSession, LocalDate renewalDate) {
//
//        overdraftSession.setStatus("EXPIRED");
//        overdraftSession = overdraftSessionRepository.save(overdraftSession);
//
//        OverdraftSessionModel newOverdraftSessionModel = new OverdraftSessionModel();
//        newOverdraftSessionModel.setOverdraftId(overdraftContract.getId());
//        newOverdraftSessionModel.setPrincipal(overdraftSession.getPrincipal());
//        newOverdraftSessionModel
//                .setAccruedInterest(
//                        overdraftSession.getAccruedInterest());
//        newOverdraftSessionModel.setPenalty(overdraftSession.getPenalty());
//        newOverdraftSessionModel
//                .setTaxesAndCharges(
//                        overdraftSession.getTaxesAndCharges());
//        BigDecimal dayDiff = CommonUtil.getTotalNumberOfDays(
//                overdraftContract.getDueDateDurationValue(),
//                overdraftContract.getDueDateDuration());
//        newOverdraftSessionModel
//                .setDueDate(renewalDate
//                        .plusDays(dayDiff.longValue()));
//        newOverdraftSessionModel.setStatus("ACTIVE");
//        newOverdraftSessionModel
//                .setDateCreated(new Timestamp(
//                        System.currentTimeMillis()));
//        newOverdraftSessionModel.setLastEodDate(renewalDate);
//        overdraftSession = overdraftSessionRepository.save(newOverdraftSessionModel);
//
//        return overdraftSession;
//    }
//
//    public BigDecimal getSumOfOverdraftAmountUsed(String accountNumber) {
//            Accounts accounts = accountsRepository.findByAccountNoAndHasOverdraftAndClearedBalanceIsLessThan(
//                    accountNumber, true, BigDecimal.ZERO);
//            BigDecimal totalAmount = BigDecimal.ZERO;
//                    if (accounts != null && accounts.getClearedBalance() != null) {
//                        totalAmount = accounts.getClearedBalance().abs();
//                    }
//            log.info("Successfully retrieved overdraft amount for account {}: {}", accountNumber, totalAmount);
//            return totalAmount;
//    }
//
//
//    @Transactional
//    public BigDecimal getAccountOverdraftBalance(OverdraftContractModel overdraftContract) {
//
//        BigDecimal currentOverDrawnBalance = getSumOfOverdraftAmountUsed(overdraftContract.getAccountNumber());
//
//        log.info("CAMS Overdraft SP returns overdraft balance {} for account {} at time {}", currentOverDrawnBalance,
//                overdraftContract.getAccountNumber(), LocalDateTime.now());
//
//        return currentOverDrawnBalance;
//    }
//
//    @Transactional
//    public BigDecimal getAccountOverdraftBalance(String accountNumber) {
//
//        BigDecimal currentOverDrawnBalance = getSumOfOverdraftAmountUsed(accountNumber);
//
//        log.info("CAMS Overdraft SP returns overdraft balance {} for account {} at time {}", currentOverDrawnBalance,
//                accountNumber, LocalDateTime.now());
//
//        return currentOverDrawnBalance;
//
//    }
//}

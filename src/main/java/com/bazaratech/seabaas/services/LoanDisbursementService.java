package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.journal.JournalTransactionReversalClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.ImpactedLedgerDto;
import com.bazaratech.seabaas.dto.request.JournalTransactionReversalDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.enums.NotificationEventType;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.IntStream;


@Service
@Slf4j
public class LoanDisbursementService {

    public static final String DECIMAL_PATTERN = "#.####";
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final LoanDisbursementsRepository loanDisbursementsRepository;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final CustomerJournalCreatorClient customerJournalCreatorClient;
    private final ObjectMapper objectMapper;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final TaxDetailRetriever taxDetailRetriever;
    private final ChargesAndTaxesRepository chargesAndTaxesRepository;
    private final EquityContributionRepository equityContributionRepository;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final JournalTransactionReversalClient journalTransactionReversalClient;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EmailNotificationService emailNotificationService;
    private final InAppNotificationService inAppNotificationService;
    private final ChargeService chargeService;
    private List<CustomerJournalDto.CreditEntries> creditEntries;
    private List<CustomerJournalDto.DebitEntries> debitEntries;
    private Collection<ChargeAndTaxModel> chargeAndTaxModels;
    private Collection<EquityContributionModel> equityContributionModels;
    private AccountRetrieverClient accountRetrieverClient;
    private final LoanAssetRepository loanAssetRepository;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;

    @Autowired
    public LoanDisbursementService(final LoanRepository loanRepository, LoanRestructuringRepository loanRestructuringRepository, final RetrieveProductCreditFactoryDetails productDetails, final ChargeDetailRetriever chargeDetailsRetriever,
                                   final CustomerJournalCreatorClient customerJournalCreatorClient, final ObjectMapper objectMapper, final LoanRequestRepository loanRequestRepository,
                                   final TaxDetailRetriever taxDetailRetriever, final ChargesAndTaxesRepository chargesAndTaxesRepository, final AccountRetrieverClient accountRetrieverClient,
                                   final EquityContributionRepository equityContributionRepository,
                                   final JournalTransactionReversalClient journalTransactionReversalClient,
                                   final RetrieveUserDetailsService retrieveUserDetailsService, final LoanDisbursementsRepository loanDisbursementsRepository, LoanRepaymentScheduleService loanRepaymentScheduleService, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                   final EmailNotificationService emailNotificationService, final InAppNotificationService inAppNotificationService,
                                   final ChargeService chargeService, LoanAssetRepository loanAssetRepository, AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo) {
        this.loanRepository = loanRepository;
        this.loanRestructuringRepository = loanRestructuringRepository;
        this.productDetails = productDetails;
        this.objectMapper = objectMapper;
        this.chargeDetailsRetriever = chargeDetailsRetriever;
        this.taxDetailRetriever = taxDetailRetriever;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
        this.chargesAndTaxesRepository = chargesAndTaxesRepository;
        this.accountRetrieverClient = accountRetrieverClient;
        this.equityContributionRepository = equityContributionRepository;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.loanDisbursementsRepository = loanDisbursementsRepository;
        this.loanRequestRepository = loanRequestRepository;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.emailNotificationService = emailNotificationService;
        this.inAppNotificationService = inAppNotificationService;
        this.chargeService = chargeService;
        this.loanAssetRepository = loanAssetRepository;
        this.additionalFacilityDetailsRepo = additionalFacilityDetailsRepo;
        this.journalTransactionReversalClient = journalTransactionReversalClient;
    }

    public void disburseLoanToCustomer(LoanRequestModel loanRequest, Collection<LoanDisbursementModel> loanDisbursements, Map<String, String> loanMap,
                                       AuditMetaInfoDto auditMetaInfoDto) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        AccountEventEnum eventName = AccountEventEnum.Disbursement;
        UUID loanId = loanRequest.getLoanId();
        Collection<LoanDisbursementModel> updatedLoanDisbursementModels = new HashSet<>();
        creditEntries = new ArrayList<>();
        debitEntries = new ArrayList<>();
        chargeAndTaxModels = new HashSet<>();
        equityContributionModels = new HashSet<>();
        List<String> successfulJournalTransactionIds = new LinkedList<>();
        boolean isEquityContributionSufficientlyFunded = false;

        log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer |  initiating tranches loanRequest disbursement for loanRequest id [{}] ", loanRequest.getLoanId());
        try {
            JournalResponseStatus journalStatusResponse;
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanRequest.getProductId());

            LoanDetailDto loanDetailDto = LoanDetailDto.builder()
                    .loanContractAccount(loanRequest.getLoanAccount())
                    .createdBy(loanRequest.getCreatedBy())
                    .createdById(loanRequest.getCreatedById())
                    .disbursementAcct(loanRequest.getDisburseAcct())
                    .isRequest(true)
                    .initiatorBranch(loanRequest.getInitiatorBranch())
                    .reviewedBy(loanRequest.getReviewedBy())
                    .reviewerBranch(loanRequest.getReviewerBranch())
                    .id(loanRequest.getRequestId())
                    .build();

            //sb - equityContribution
            log.info("EquityContributionEnabled?: {}", loanRequest.isEquityContributionRequired());
            if (loanRequest.getStatus() != null && loanRequest.getStatus().equals(LoanStatus.APPROVED) && productResponseDto != null && productResponseDto.getResponseData() != null && productResponseDto.getResponseData().getProductEligibilityCriteria() != null
                    && productResponseDto.getResponseData().getProductEligibilityCriteria().isRequireEquityContrib()
            ) {
                loanRequest.setEquityContributionRequired(true);
                isEquityContributionSufficientlyFunded = isEquityContributionFunded(loanRequest);

            }

            loanDisbursements.stream()
                    .filter(disbursement -> (loanRequest.getStatus().equals(LoanStatus.APPROVED) || loanRequest.getStatus().equals(LoanStatus.DISBURSED)) && disbursement.getDisbursementStatus().equals(DisbursementStatusEnum.PENDING))
                    .filter(disbursement -> (loanRequest.getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL) && disbursement.getTranchId() == 1) ||
                            (LocalDate.now().isAfter(disbursement.getScheduledDisbursementDate().toLocalDate()) || disbursement.getScheduledDisbursementDate().toLocalDate().isEqual(LocalDate.now())))
                    .forEach(disbursement -> {

                        String recipientAccountNumber = isDisbursementToOtherCustomerAccount(loanRequest) ? loanRequest.getOtherAcctNo() : loanRequest.getDisburseAcct();
                        //sb
                        if (loanRequest.isEquityContributionRequired()) {
                            recipientAccountNumber = loanRequest.getDisburseAcct();
                        }
                        CustomerJournalDto.CreditEntries creditEntry = CustomerJournalDto.CreditEntries.builder()
                                .creditAmount(roundBigDecimalAmount(disbursement.getAmount()))
                                .creditAccountNumber(recipientAccountNumber)
                                .creditNarration("Disbursement For LoanRequest ID " + disbursement.getRequestId() + " | Loan amount: " + loanRequest.getCurrency() + ". " + disbursement.getAmount().doubleValue())
                                .build();

                        CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
                                .debitAmount(roundBigDecimalAmount(disbursement.getAmount()))
                                .debitAccountNumber(loanRequest.getLoanAccount())
                                .debitNarration("Disbursement For LoanRequest ID " + loanRequest.getRequestId() + " | Loan amount:" + loanRequest.getCurrency() + ". " + disbursement.getAmount().doubleValue() + " to customer:" + (isDisbursementToOtherCustomerAccount(loanRequest) ? loanRequest.getDisbursementAccountSource().name() : loanRequest.getCustomerName()) + " accountNumber: " + recipientAccountNumber)
                                .build();

                        creditEntries.add(creditEntry);
                        debitEntries.add(debitEntry);

                        auditMetaInfoDto.setDebitAccountLedgers(loanRequest.getLoanAccount());
                        auditMetaInfoDto.setCreditAccountLedgers(recipientAccountNumber);

                        disbursement.setCreatedById(userProfile.getId());
                        disbursement.setCreatedBy(getUsername(userProfile));
                        disbursement.setDateCreated(LocalDateTime.now());
                        updatedLoanDisbursementModels.add(disbursement);

                        // calculate and apply upfront charge deductions on loanRequest
                        applyUpfrontChargeDeductionsOnLoanDisbursed(loanDetailDto, disbursement, productResponseDto, eventName);
                        // calculate and apply upfront tax deductions on loanRequest
                        applyUpfrontTaxDeductionsOnLoanDisbursed(loanDetailDto, disbursement, productResponseDto, eventName);
                    });

            if (!updatedLoanDisbursementModels.isEmpty()) {
                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loanRequest.getCreatedBy())
                        .approvedBy(loanRequest.getReviewedBy())
                        .transactionCategory(TRANSACTION_CATEGORY)
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                        .approvedByBranchCode(loanRequest.getReviewerBranch())
                        .thirdPartySource(SYSTEM_NAME)
                        .initiatedDate(getUTCDateTimeStamp())
                        .currencyCode(loanRequest.getCurrency())
                        .approvedDate(getUTCDateTimeStamp())
                        .valueDate(getUTCDateTimeStamp())
                        .loanContractId(loanRequest.getLoanAccount())
                        .isFuture(false)
                        .isCrossCurrency(true)
                        .creditEntries(creditEntries)
                        .debitEntries(debitEntries)
                        .build();
                String customerJournalRequestString = objectMapper.writeValueAsString(customerJournalDto);
                //sb: logic to disburse loan that has equity contribution.
                if (isEquityContributionSufficientlyFunded
                        && loanRequest.isEquityContributionRequired() && (loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER) ||
                        loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.SUSPENSE_ACCOUNT))) {
                    log.info("LoanDisbursementService | disburseLoanInTranchesToCustomer | TRANSFER THE PRINCIPAL LOAN AMOUNT TO CUSTOMER'S OTHER ACCOUNT");
                    journalStatusResponse = transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(loanRequest,creditEntries, debitEntries);
                    successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
                }else {
                    journalStatusResponse = postJournalEntry(customerJournalDto);
                    successfulJournalTransactionIds.add(journalStatusResponse.getTransactionId());
                }

                if (journalStatusResponse != null  && journalStatusResponse.is_posting_success()) {
                    try {
                        persistLoanDisbursementUpdatesOnSuccessfulJournalPosting(loanRequest, loanDisbursements, loanMap, auditMetaInfoDto,
                                loanId, updatedLoanDisbursementModels, journalStatusResponse, customerJournalRequestString);
                    } catch (Exception exception) {
                        log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | Exception occurred while persisting loan disbursements update into the database | Exception details: {}",
                                exception.getLocalizedMessage());
                        int index = 0;
                        if (successfulJournalTransactionIds != null && successfulJournalTransactionIds.size() > 0) {
                            while (index < successfulJournalTransactionIds.size()) {
                                journalReversal(successfulJournalTransactionIds.get(index));
                                index++;
                            }
                        }
                    }
                } else {
                    loanRequest.setLoanAccount(null);
                    loanRequestRepository.save(loanRequest);
                    log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | Disbursement Failed. Journal posting could not be completed: error: {} ",
                            journalStatusResponse.getError_message());
                    throw new InternalErrorException("Disbursement Failed. Journal posting could not be completed: error: " + journalStatusResponse.getError_message());
                }
            }
        } catch (Exception exception) {
            loanRequest.setLoanAccount(null);
            loanRequestRepository.save(loanRequest);
            log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | loanRequest disbursement error: ", exception);
            throw new InternalErrorException(exception.getMessage());
        }
    }

    @Transactional
    private void persistLoanDisbursementUpdatesOnSuccessfulJournalPosting(LoanRequestModel loanRequest, Collection<LoanDisbursementModel> loanDisbursements, Map<String, String> loanMap, AuditMetaInfoDto auditMetaInfoDto,
                                                                          UUID loanId, Collection<LoanDisbursementModel> updatedLoanDisbursementModels, JournalResponseStatus journalStatusResponse, String customerJournalRequestString) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        if (loanRequest.getLoanId() == null) {
            LoanModel loanModel = new LoanModel();
            BeanUtils.copyProperties(loanRequest, loanModel);
            loanModel.setStatus(LoanStatus.DISBURSED);
            loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
            loanModel.setApplicationStage(LoanActivityState.PERFORMING);
            loanModel.setIsLoanRecord(true);
            loanModel.setIsLoanRequest(false);
            loanModel.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
            LoanModel updatedLoanModel = loanRepository.save(loanModel);
            loanId = updatedLoanModel.getLoanId();
            UUID finalLoanId = loanId;
            loanDisbursements
                    .forEach(disbursementModel -> {
                        disbursementModel.setLoanId(finalLoanId);
                        loanDisbursementsRepository.save(disbursementModel);
                    });

            updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
            loanRequest.setLoanId(updatedLoanModel.getLoanId());
            loanRequest.setIsLoanRequest(false);
            loanRequest.setIsLoanRecord(false);
            loanRequest.setIsLoanDraft(false);
            loanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
            loanRequestRepository.save(loanRequest);
            updateLoanCollateralWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());
            updateAdditionalFacilityDetailsWithLoanId(loanRequest.getRequestId(), updatedLoanModel.getLoanId());

            auditMetaInfoDto.setLoanAmount(loanModel.getPrincipal().toString());
            auditMetaInfoDto.setLoanProduct(loanModel.getPrincipal().toString());
            auditMetaInfoDto.setLoanEntryInformation(loanModel.getLoanId().toString());

            //upon successful disbursement generate repayment schedule
            generateRepaymentSchedule(updatedLoanModel.getLoanId(), loanMap);
        }

        Double totalDisbursedAmount;
        if (loanId != null) {
            // log transaction requests payloads and responses into the respective disbursements records & chargesAndTax records
            updateAndSaveDisbursements(loanRequest, updatedLoanDisbursementModels, customerJournalRequestString, journalStatusResponse);
            updateAndSaveChargesAndTaxes(loanRequest, customerJournalRequestString, journalStatusResponse);
            if (equityContributionModels != null && equityContributionModels.size() > 0) {
                equityContributionModels.forEach(equityContributionRepository::save);
            }

            totalDisbursedAmount = loanDisbursementsRepository.findAllByLoanId(loanId).stream()
                    .filter(disbursement -> disbursement.getDisbursementStatus().equals(DisbursementStatusEnum.DISBURSED))
                    .mapToDouble(disbursement -> disbursement.getAmount().doubleValue())
                    .sum();

            if (totalDisbursedAmount > 0.00) {
                LoanModel loan = loanRepository.findByLoanId(loanId).get();
                loan.setDisburseAmount(BigDecimal.valueOf(totalDisbursedAmount));
                loan.setLastModifiedBy(userProfile.getUsername());
                loan.setLastModifiedById(userProfile.getId());
                loan.setLastModifiedDate(Timestamp.valueOf(LocalDateTime.now()));
                loan.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));
                loanRepository.save(loan);

                // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_DISBURSEMENT_EVENT,
                        true, loan.getLoanId());
                emailNotificationService.sendLoanDisbursementEmailNotification(loan, totalDisbursedAmount);
            }
        }
    }

    private void updateLoanCollateralWithLoanId(UUID requestId, UUID loanId) {
        loanAssetRepository.findAllByRequestId(requestId).stream()
                .peek(loanRequest -> {
                    loanRequest.setLoanId(loanId);
                    loanRequest.setIsRequest(false);
                })
                .forEach(loanAssetRepository::save);
    }
    private void updateAdditionalFacilityDetailsWithLoanId(UUID requestId, UUID loanId) {
        additionalFacilityDetailsRepo.findByRequestId(requestId).stream()
                .peek(additionalDetails -> additionalDetails.setLoanId(loanId))
                .forEach(additionalFacilityDetailsRepo::save);
    }

    private void updateAndSaveDisbursements(LoanRequestModel loanRequest, Collection<LoanDisbursementModel> updatedLoanDisbursementModels, String customerJournalRequestString,
                                            JournalResponseStatus journalStatusResponse) {
        updatedLoanDisbursementModels
                .forEach(disbursement -> {
                    disbursement.setJournal_request_body(customerJournalRequestString);
                    disbursement.setJournal_response_body(journalStatusResponse.getJournal_response_body());
                    disbursement.setDisbursementStatus(journalStatusResponse.is_posting_success() ? DisbursementStatusEnum.DISBURSED : DisbursementStatusEnum.PENDING);
                    disbursement.setDisbursed(journalStatusResponse.is_posting_success());
                    loanDisbursementsRepository.save(disbursement);
                });
    }

    private void updateAndSaveChargesAndTaxes(LoanRequestModel loanRequest, String customerJournalRequestString,
                                              JournalResponseStatus journalStatusResponse) {
        chargeAndTaxModels
                .forEach(chargeAndTaxModel -> {
                    chargeAndTaxModel.setJournalPosted(journalStatusResponse.is_posting_success());
                    chargeAndTaxModel.setChargeTaxRequestJson(customerJournalRequestString);
                    chargeAndTaxModel.setChargeTaxResponseJson(journalStatusResponse.getJournal_response_body());
                    chargeAndTaxModel.setDateCreated(LocalDateTime.now());
                    chargeAndTaxModel.setCreatedBy(loanRequest.getCreatedBy());
                    chargeAndTaxModel.setCreatedById(loanRequest.getCreatedById());
                    chargeAndTaxModel.setLoanId(loanRequest.getLoanId());
                    chargesAndTaxesRepository.save(chargeAndTaxModel);
                });
    }


    private void updateLoanRestructureWithLoanId(LoanRequestModel loanRequestModel, LoanModel loanModel, UserProfileDto userProfile) {

        Optional<LoanRestructuring> optionalLoanRestructuring = loanRestructuringRepository.findByLoanRequestId(loanRequestModel.getRequestId());
        if (optionalLoanRestructuring.isEmpty()) {
            log.error("LoanRestructuring not found for loanRequestId: {}", loanRequestModel.getRequestId());
            return;
        }

        String modifier = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());
        LoanRestructuring loanRestructuring = optionalLoanRestructuring.get();
        loanRestructuring.setLoanId(loanModel.getLoanId());
        loanRestructuring.setLastModifiedBy(modifier);
        loanRestructuring.setLastModifiedDate(getCurrentTimestamp());
        loanRestructuring.setLastModifiedById(userProfile.getId());
        loanRestructuringRepository.save(loanRestructuring);
    }

    @Async
    protected void generateRepaymentSchedule(UUID loanId, Map<String, String> loanMap) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, false, false, false);

        Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection = loanRepaymentScheduleRepository.findByLoanId(loanId);
        LocalDateTime dueDate = getLongestDueDateForLoanId(repaymentScheduleModelCollection, loanId);
        loanMap.put("MaturityDate", Timestamp.valueOf(dueDate).toString());

        Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
        if (loanOptional.isPresent()) {
            LoanModel loan = loanOptional.get();
            loan.setLoanMaturityDate(Timestamp.valueOf(dueDate));

            loanRepository.save(loan);
        }

    }

    private LocalDateTime getLongestDueDateForLoanId(Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection, UUID loanId) {
        Optional<LoanRepaymentScheduleModel> result = repaymentScheduleModelCollection.stream()
                .filter(repaymentSchedule -> repaymentSchedule.getLoanId().equals(loanId))
                .max(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate));

        return result.map(LoanRepaymentScheduleModel::getDueDate).orElse(null);
    }

    //currently works for disbursement to other-customer's account & it's using %. No validation for disbursement to primary account
    private void transferEquityContributionAmount(LoanRequestModel loanRequest) {
        log.info("LoanDisbursementService | transferEquityContributionAmount |  initiating equity contribution deductions for loan request id [{}] ", loanRequest.getRequestId());
        JournalResponseStatus journalResponse;
        Optional<EquityContributionModel> equity = equityContributionRepository.findEquityByRequestId(loanRequest.getRequestId());
        if ((loanRequest.getEquityContribution() != null && loanRequest.getEquityContribution().intValue() > 0) && (equity.isEmpty() || !equity.get().isTransactionSuccess())
            //&& isDisbursementToOtherCustomerAccount(loanRequest)
        ) {
            try {
                String accessToken = CommonUtil.getCurrentUserToken();
                ResponseEntity<AccountRetrieverResponseDto> accountdetails;
                if (loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.CUSTOMER_REPAYMENT_ACCOUNT)) {
                    accountdetails = accountRetrieverClient.fetchAccountDetails(loanRequest.getDisburseAcct(), CommonUtil.prependBearerToAccessToken(accessToken));
                    //validate if account has sufficient funds
                } else {
                    accountdetails = accountRetrieverClient.fetchAccountDetails(loanRequest.getAcctNo(), CommonUtil.prependBearerToAccessToken(accessToken));
                }
                log.info("ACCOUNT OBJECT: {}", objectMapper.writeValueAsString(accountdetails));

                BigDecimal equityAmount = BigDecimal.valueOf(loanRequest.getEquityContribution().doubleValue());//loanRequest.getPrincipal().multiply(new BigDecimal(loanRequest.getEquityContribution()).divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));

                log.info("LoanDisbursementService | transferEquityContributionAmount | equityAmount: {}", equityAmount);

                if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null ||
                        accountdetails.getBody().getValue().getClearedBalance() == null) {
                    throw new UnProcessableEntityException("Exception occurred while processing the account balance. Account response is missing account balance attribute");
                }
                if (accountdetails.getBody().getValue().getClearedBalance().compareTo(equityAmount) < 0) {
                    String msg = String.format("Insufficient balance. Equity contribution amount of %s. %s must be available in the repayment account: %s to complete this transaction", loanRequest.getCurrency(), equityAmount, loanRequest.getRepaymentAcct());
                    log.info(msg);
                    throw new NotFoundException(msg);
                } else {
                    CustomerJournalDto.CreditEntries creditEntry = CustomerJournalDto.CreditEntries.builder()
                            .creditAmount(roundBigDecimalAmount(equityAmount))
                            .creditNarration("Equity contribution |  For Loan Request [" + loanRequest.getRequestId() + "] | Applied by customer : "
                                    + loanRequest.getCustomerName() + " | Deducted from Account Number: "
                                    + loanRequest.getRepaymentAcct())
                            .creditAccountNumber(loanRequest.getOtherAcctNo())
                            .build();

                    CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
                            .debitAmount(roundBigDecimalAmount(equityAmount))
                            .debitNarration("Equity contribution Deduction | Loan product applied : " + loanRequest.getProductName())
                            .debitAccountNumber(loanRequest.getRepaymentAcct())
                            .build();

                    CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                            .requestId(UUID.randomUUID().toString())
                            .initiatedBy(loanRequest.getCreatedBy())
                            .approvedBy(loanRequest.getReviewedBy())
                            .transactionCategory(TRANSACTION_CATEGORY)
                            .transactionSource(TRANSACTION_SOURCE)
                            .transactionSubSource(TRANSACTION_SUBSOURCE)
                            .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                            .approvedByBranchCode(loanRequest.getReviewerBranch()) // need to change this
                            .thirdPartySource(SYSTEM_NAME)
                            .initiatedDate(getUTCDateTimeStamp())
                            .currencyCode(loanRequest.getCurrency())
                            .approvedDate(getUTCDateTimeStamp())
                            .valueDate(getUTCDateTimeStamp())
                            .loanContractId(loanRequest.getLoanAccount())
                            .isFuture(false)
                            .isCrossCurrency(true)
                            .creditEntries(List.of(creditEntry))
                            .debitEntries(List.of(debitEntry))
                            .build();

                    journalResponse = postJournalEntry(customerJournalDto);
                    // logs the transaction in equity_contribution table
                    EquityContributionModel equityContributionModel = new EquityContributionModel();
                    equityContributionModel.setRequestId(loanRequest.getRequestId());
                    equityContributionModel.setJournal_request_body(getCustomerJournalString(customerJournalDto));
                    equityContributionModel.setJournal_response_body(journalResponse.getJournal_response_body());
                    equityContributionModel.setDateCreated(LocalDateTime.now());
                    equityContributionModel.setCreatedBy(SYSTEM_NAME);
                    equityContributionModel.setCreatedById(loanRequest.getReviewedById());
                    equityContributionModel.setTransactionSuccess(journalResponse.is_posting_success());
                    equityContributionModel.setTransactionReversed(false);
                    equityContributionRepository.save(equityContributionModel);
                    log.info("CorporateLoanDisbursementService | transferEquityContributionAmount |  Equity contribution of amount:{} deducted successfully from customer's repayment account ", equityAmount);
                }
            } catch (Exception exception) {
                log.error("Exception occurred: Exception details " + exception.getLocalizedMessage());
                throw new InternalErrorException(exception.getLocalizedMessage());
            }
        }
    }

    private boolean isDisbursementToOtherCustomerAccount(LoanRequestModel loanRequestModel) {
        return (loanRequestModel.getOtherAcctNo() != null && (!loanRequestModel.getDisburseAcct().equals(loanRequestModel.getOtherAcctNo()) || !loanRequestModel.getRepaymentAcct().equals(loanRequestModel.getOtherAcctNo())) &&
                loanRequestModel.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.ACCOUNT_INFORMATION_OF_ANY_OTHER_CUSTOMER));
    }

    public void applyUpfrontChargeDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanDisbursementModel loanDisbursement,
                                                            final ProductResponseDto productResponseDtos,
                                                            AccountEventEnum eventName) {

        ResponseBodyWrapperDto<List<ChargeResponseDto>> chargesResponseWrapperDto = chargeService.getAllChargesByLoanIdOrRequestId(loanDetailDto.getId(), loanDetailDto.isRequest());

        try {
            if (chargesResponseWrapperDto != null && chargesResponseWrapperDto.getData() != null) {
                List<ChargeResponseDto> listOfChargesAndTaxes = chargesResponseWrapperDto.getData();
                if (listOfChargesAndTaxes != null && listOfChargesAndTaxes.size() > 0) {
                    log.info("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | chargeAndTaxResponseDto | object: {}", objectMapper.writeValueAsString(chargesResponseWrapperDto));
                    listOfChargesAndTaxes.stream()
                            .filter((charge) -> charge.getAccountingEventType().equals(eventName) && charge.getCharge_value() != null)
                            .forEach((charge) -> {

                                BigDecimal totalPayableCharge = calculateTotalPayableChargesOnLoan(charge.getCharge_value(), loanDisbursement.getAmount());

                                // If charge is > 0 then create a journal for the charge
                                if (totalPayableCharge.compareTo(BigDecimal.ZERO) > 0) {
                                    String currency = charge.getCurrency();
                                    ImpactedLedgerDto ledger = extractAccountLedger(charge.getImpactedLedgers());
                                    if (ledger != null && ledger.getLedgerCode() != null) {
                                        String revenueLedger = ledger.getLedgerCode();
                                        CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                                .creditAmount(roundBigDecimalAmount(totalPayableCharge))
                                                .creditNarration(eventName + " | Upfront charge [" + charge.getName()
                                                        + "]  | LoanRequest ID[" + loanDisbursement.getRequestId() + "] | on loan disbursement of " + currency + ". " + loanDisbursement.getAmount())
                                                .creditAccountNumber(revenueLedger)
                                                .build();

                                        // create debit entry - that will later be posted to the journal
                                        CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                                .debitAmount(roundBigDecimalAmount(totalPayableCharge))
                                                .debitNarration(eventName + " | Upfront charge deduction for [" + charge.getName()
                                                        + "] | LoanRequest ID[" + loanDisbursement.getRequestId() + "]| Of amount " + currency + ". " + loanDisbursement.getAmount())
                                                .debitAccountNumber(loanDetailDto.getDisbursementAcct())
                                                .build();

                                        creditEntries.add(chargeCreditEntry);
                                        debitEntries.add(chargeDebitEntry);

                                        // create a chargeAndTax object representing the transaction that will later be logged into the database
                                        ChargeAndTaxModel chargeModel = createChargeObjectAppendToCollections(loanDetailDto, loanDisbursement, charge, totalPayableCharge);
                                        chargeAndTaxModels.add(chargeModel);

                                        // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                        if (charge.getChargeApplicableTaxArray() != null) {
                                            charge.getChargeApplicableTaxArray().stream()
                                                    .forEach((applicableTax) -> {
                                                        String accessToken = CommonUtil.getCurrentUserToken();

                                                        TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTaxId().toString(), CommonUtil.prependBearerToAccessToken(accessToken));
                                                        if (taxResponseBodyDto != null) {
                                                            BigDecimal totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);

                                                            if (totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
                                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                                                        .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                                                        .creditNarration(eventName + "| Tax charge on charge [" + charge.getName()
                                                                                + "]  | LoanRequest ID[" + loanDisbursement.getRequestId() + "] | Of total charge amount of [" + taxResponseBodyDto.getData().getCurrency() + ". " + totalPayableCharge +
                                                                                "] | on loan disbursement of amount " + taxResponseBodyDto.getData().getCurrency() + ". " + loanDisbursement.getAmount())
                                                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                                                        .build();

                                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                                                        .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                                                        .debitNarration(eventName + "| Tax charge on for Charge  [" + charge.getName() + "]  |" +
                                                                                " LoanRequest ID[" + loanDisbursement.getRequestId() + "] " +
                                                                                "| Of of total amount of " + taxResponseBodyDto.getData().getCurrency() + ". " + totalPayableCharge)
                                                                        .debitAccountNumber(loanDetailDto.getDisbursementAcct())
                                                                        .build();

                                                                creditEntries.add(taxCreditEntry);
                                                                debitEntries.add(taxDebitEntry);

                                                                // create a tax object representing the transaction that will later be logged into the database
                                                                ChargeAndTaxModel taxModel = createTaxObjectAppendToCollections(loanDetailDto, loanDisbursement, taxResponseBodyDto, totalPayableTax);
                                                                chargeAndTaxModels.add(taxModel);
                                                            }
                                                        }
                                                    });
                                        }
                                    }
                                }
                            });
                }
            }
        } catch (Exception exception) {
            log.error("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | Exception occurred calculating disbursement charges {}", exception.getLocalizedMessage());
        }
    }

    @Transactional
    public void applyUpfrontTaxDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanDisbursementModel disbursementModel, final ProductResponseDto productResponseDto,
                                                         AccountEventEnum eventName) {

        String accessToken = CommonUtil.getCurrentUserToken();

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Iterate through all applied tax, calculate the tax amount charged, create a journal and add to the customerJournalList
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            if (taxResponseBodyDto != null) {
                                BigDecimal totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), disbursementModel.getAmount());

                                // If totalPayableTax is > 0 then create a journal for the charge
                                if (totalPayableTax.compareTo(BigDecimal.ZERO) > 0) {
                                    String currency = taxResponseBodyDto.getData().getCurrency();
                                    CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                            .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                            .creditNarration(eventName + "| Tax charge for  [" + tax.getChargeName() + "]  |" +
                                                    " Loan ID[" + loanDetailDto.getId() + "] | on loan disbursement of " + currency + ". " + disbursementModel.getAmount())
                                            .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                            .build();

                                    CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                            .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                            .debitNarration(eventName + "| Tax charge for  [" + tax.getChargeName() + "]  |" +
                                                    " Loan ID[" + loanDetailDto.getId() + "]")
                                            .debitAccountNumber(loanDetailDto.getDisbursementAcct())
                                            .build();

                                    creditEntries.add(taxCreditEntry);
                                    debitEntries.add(taxDebitEntry);

                                    // create a chargeAndTax object representing the transaction that will later be logged into the database
                                    ChargeAndTaxModel taxModel = createTaxObjectAppendToCollections(loanDetailDto, disbursementModel, taxResponseBodyDto, totalPayableTax);
                                    chargeAndTaxModels.add(taxModel);
                                }
                            }
                        });
            }
        }
    }

    private ChargeAndTaxModel createChargeObjectAppendToCollections(LoanDetailDto loanDetailDto, LoanDisbursementModel disbursementModel,
                                                                    ChargeResponseDto charge, BigDecimal totalPayableCharge) {

        ChargeValue chargeValue = charge.getCharge_value().stream().findFirst().get();
        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setName(charge.getName());
        chargeModel.setChargeAmountType(chargeValue.getCharge_amount_type().name());
        chargeModel.setCharge(totalPayableCharge);
        chargeModel.setLedger(charge.getImpactedLedgers().get(0).getLedgerCode());
        chargeModel.setDescription("Upfront " + charge.getName() + " on loan disbursement");
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setJournalPosted(false);
        chargeModel.setDisbursementId(disbursementModel);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loanDetailDto.getCreatedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        if (disbursementModel.getLoanId() != null) {
            chargeModel.setLoanId(disbursementModel.getLoanId());
        }
        return chargeModel;
    }

    private ChargeAndTaxModel createTaxObjectAppendToCollections(LoanDetailDto loanDetailDto, LoanDisbursementModel disbursementModel,
                                                                 TaxResponseBodyDto taxResponseBodyDto, BigDecimal totalTaxCharge) {

        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setName(taxResponseBodyDto.getData().getName());
        chargeModel.setCharge(totalTaxCharge);
        chargeModel.setLedger(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code());
        chargeModel.setDescription("Upfront Tax on loan disbursement");
        chargeModel.setDescription("Tax charge for :" + taxResponseBodyDto.getData().getName());
        chargeModel.setInitiateChargeDeduction(true);
        chargeModel.setJournalPosted(false);
        chargeModel.setDisbursementId(disbursementModel);
        chargeModel.setCreatedBy(SYSTEM_NAME);
        chargeModel.setCreatedById(loanDetailDto.getCreatedById());
        chargeModel.setDateCreated(LocalDateTime.now());
        if (disbursementModel.getLoanId() != null) {
            chargeModel.setLoanId(disbursementModel.getLoanId());
        }
        return chargeModel;
    }

    public BigDecimal getTotalTaxAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                       String eventName, BigDecimal amount, final String accessToken) {

        BigDecimal totalPayableTax = BigDecimal.ZERO;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableTax = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes) && entry.getEvent().equalsIgnoreCase(eventName))
                        .map((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            return calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                        }).reduce(BigDecimal.ZERO, BigDecimal::add);
            }
        }
        return totalPayableTax;
    }

    public BigDecimal getTotalChargesAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                           String eventName, BigDecimal amount, final String accessToken) {

        BigDecimal totalPayableCharges = BigDecimal.ZERO;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableCharges = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .map((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            return calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), amount);
                        })
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
            }
        }

        return totalPayableCharges;
    }

    public BigDecimal getTotalTaxAppliedToChargesPerAccountEvent(final ProductResponseDto productResponseDto,
                                                                 String eventName, BigDecimal amount, final String accessToken) {

        BigDecimal totalPayableTaxOnCharges = BigDecimal.ZERO;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {

                for (ChargesTaxesPenaltyDto charge : chargeAndTaxResponseDto.getChargesTaxesPenalties()) {
                    if (charge.getApplicableType().equals(ChargeAndTaxApplicableType.Charges) && charge.getEvent().equalsIgnoreCase(eventName)) {
                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));

                        totalPayableTaxOnCharges = chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                .map((applicableTax) -> {
                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), CommonUtil.prependBearerToAccessToken(accessToken));
                                    return calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                                }).reduce(BigDecimal.ZERO, BigDecimal::add);
                    }
                }
            }
        }
        return totalPayableTaxOnCharges;
    }

    @SneakyThrows
    public BigDecimal calculateTotalPayableChargesOnLoan(Collection<ChargeValue> chargeValues, BigDecimal principleAmount) {
        log.info("LoanDisbursementService | calculateTotalPayableChargesOnLoan | calculate charge on loan of {}", objectMapper.writeValueAsString(chargeValues));

        BigDecimal totalCharge = BigDecimal.ZERO;

        for (ChargeValue chargeValue : chargeValues) {
            String chargeType = chargeValue.getCharge_type().toLowerCase();
            ChargeType applicableAmountType = chargeValue.getCharge_amount_type();
            BigDecimal chargeAmount = chargeValue.getCharge_amount() != null ? new BigDecimal(String.valueOf(chargeValue.getCharge_amount())) : BigDecimal.ZERO;

            switch (chargeType) {
                case FIXED_CHARGE_TYPE -> {
                    BigDecimal percentageValue = chargeValue.getCharge_amount()
                            .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    BigDecimal perIntervalChargeAmount = chargeValue.getCharge_interval_value();

                    int totalIntervals = 0;
                    if (perIntervalChargeAmount.intValue() > 0) {
                        totalIntervals = principleAmount.divide(perIntervalChargeAmount, 3, RoundingMode.HALF_DOWN).intValue();
                    }
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(BigDecimal.valueOf(IntStream.range(0, totalIntervals)
                                    .mapToObj(interval -> perIntervalChargeAmount.multiply(percentageValue))
                                    .mapToDouble(BigDecimal::doubleValue)
                                    .sum()));
                        } else {
                            totalCharge = totalCharge.add(percentageValue.multiply(principleAmount));
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(chargeAmount.multiply(new BigDecimal(totalIntervals)));
                        } else {
                            totalCharge = totalCharge.add(chargeValue.getCharge_amount());
                        }
                    }
                }
                case VARIABLE_CHARGE_TYPE -> {
                    BigDecimal perIntervalChargeAmount = chargeValue.getCharge_interval_value();
                    BigDecimal maximumTransactionValue = chargeValue.getMaximum_transaction_value();
                    BigDecimal minimumTransactionValue = chargeValue.getMinimum_transaction_value();

                    if (principleAmount.compareTo(minimumTransactionValue) <= 0) {
                        continue;
                    }

                    boolean principalWithinTransactionRange = principleAmount.compareTo(minimumTransactionValue) > 0 && principleAmount.compareTo(maximumTransactionValue) < 0;
                    BigDecimal totalIntervals = BigDecimal.ZERO;
                    if (perIntervalChargeAmount.intValue() > 0) {
                        totalIntervals = maximumTransactionValue.subtract(minimumTransactionValue)
                                .divide(perIntervalChargeAmount, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    }
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        BigDecimal percentageValue = chargeValue.getCharge_amount()
                                .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

                        if (principalWithinTransactionRange && perIntervalChargeAmount.intValue() > 0) {
                            totalIntervals = principleAmount.subtract(minimumTransactionValue).divide(perIntervalChargeAmount, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                        }
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(minimumTransactionValue.multiply(percentageValue).multiply(totalIntervals));
                        } else {
                            totalCharge = totalCharge.add(percentageValue.multiply(maximumTransactionValue.subtract(minimumTransactionValue)));
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            totalCharge = totalCharge.add(chargeAmount.multiply(totalIntervals));
                        } else {
                            totalCharge = totalCharge.add(chargeValue.getCharge_amount());
                        }
                    }
                }
                case COMPARE_CHARGE_TYPE -> {
                    BigDecimal percentageValue = chargeValue.getCompare_charge_percentage_value()
                            .divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
                    chargeAmount = chargeValue.getCompare_charge_currency_value();
                    BigDecimal computedPercentageCharge = percentageValue.multiply(principleAmount);

                    if (chargeValue.getCompare_charge_parameter().equalsIgnoreCase(LARGEST_OF_COMPARE_PARAMETER)) {
                        totalCharge = totalCharge.add(computedPercentageCharge.max(chargeAmount));
                    } else {
                        totalCharge = totalCharge.add(computedPercentageCharge.min(chargeAmount));
                    }
                }
            }
        }
        return totalCharge;
    }


    public BigDecimal calculateTotalPayableTaxChargeOnLoan(Collection<TaxResponseBodyDto.TaxData.TaxValue> applicableTaxValues,
                                                           BigDecimal principleAmount) {

        BigDecimal totalTax = BigDecimal.ZERO;
        for (TaxResponseBodyDto.TaxData.TaxValue taxValue : applicableTaxValues) {
            if (taxValue.getTax_amount() != null) {
                String taxType = taxValue.getTax_type().toLowerCase();
                ChargeType applicableAmountType = taxValue.getTax_amount_type();
                BigDecimal taxAmount = taxValue.getTax_amount() != null ? new BigDecimal(taxValue.getTax_amount()) : BigDecimal.ZERO;

                switch (taxType) {
                    case FIXED_TAX_TYPE -> {
                        BigDecimal perIntervalTaxAmount = taxValue.getTax_interval_value() != null ? new BigDecimal(taxValue.getTax_interval_value()) : BigDecimal.ZERO;
                        int totalIntervals = 0;
                        if (perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = principleAmount.divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN).intValue();
                        }
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            BigDecimal percentageValue = new BigDecimal(taxValue.getTax_amount()).divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);

                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(BigDecimal.valueOf(
                                        IntStream.range(0, totalIntervals)
                                                .mapToObj(interval -> perIntervalTaxAmount.multiply(percentageValue))
                                                .mapToDouble(BigDecimal::doubleValue)
                                                .sum()));
                                totalTax = totalTax.add(principleAmount.remainder(perIntervalTaxAmount).multiply(percentageValue));
                            } else {
                                totalTax = totalTax.add(percentageValue.multiply(principleAmount));
                            }
                        } else {
                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(taxAmount.multiply(new BigDecimal(totalIntervals)));
                            } else {
                                totalTax = totalTax.add(new BigDecimal(String.valueOf(taxAmount)));
                            }
                        }
                    }
                    case VARIABLE_TAX_TYPE -> {
                        if (principleAmount.compareTo(new BigDecimal(taxValue.getMinimum_transaction_value() != null ? taxValue.getMinimum_transaction_value() : "0.0")) <= 0) {
                            continue;
                        }

                        BigDecimal perIntervalTaxAmount = new BigDecimal(taxValue.getTax_interval_value());
                        BigDecimal maximumTransactionValue = new BigDecimal(taxValue.getMaximum_transaction_value() != null ? taxValue.getMaximum_transaction_value() : "0.0");
                        BigDecimal minimumTransactionValue = new BigDecimal(taxValue.getMinimum_transaction_value() != null ? taxValue.getMinimum_transaction_value() : "0.0");

                        boolean isPrincipalWithinTransactionRange = principleAmount.compareTo(minimumTransactionValue) > 0 && principleAmount.compareTo(maximumTransactionValue) < 0;
                        BigDecimal totalIntervals = BigDecimal.ZERO;
                        if (principleAmount.compareTo(maximumTransactionValue) > 0 && perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = maximumTransactionValue.subtract(minimumTransactionValue).divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN);
                        } else if (isPrincipalWithinTransactionRange && perIntervalTaxAmount.intValue() > 0) {
                            totalIntervals = principleAmount.subtract(minimumTransactionValue).divide(perIntervalTaxAmount, 3, RoundingMode.HALF_DOWN);
                        }
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            BigDecimal percentageValue = new BigDecimal(taxValue.getTax_amount()).divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);

                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(BigDecimal.valueOf(
                                        IntStream.range(0, totalIntervals.intValue())
                                                .mapToObj(interval -> minimumTransactionValue.multiply(percentageValue))
                                                .mapToDouble(BigDecimal::doubleValue)
                                                .sum()));
                            } else {
                                totalTax = totalTax.add(percentageValue.multiply(maximumTransactionValue.subtract(minimumTransactionValue)));
                            }
                        } else {
                            if (taxValue.isTax_interval()) {
                                totalTax = totalTax.add(taxAmount.multiply(totalIntervals));
                            } else {
                                totalTax = totalTax.add(new BigDecimal(String.valueOf(taxAmount)));
                            }
                        }
                    }
                    case COMPARE_TAX_TYPE -> {
                        BigDecimal percentageValue = new BigDecimal(taxValue.getCompare_tax_percentage_value() != null ? taxValue.getCompare_tax_percentage_value() : "0.0").divide(new BigDecimal("100"), 3, RoundingMode.HALF_DOWN);
                        BigDecimal computedPercentageCharge = percentageValue.multiply(principleAmount);
                        totalTax = totalTax.add(computedPercentageCharge.max(new BigDecimal(String.valueOf(taxAmount))));
                    }
                }
            }
        }
        return CommonUtil.roundBigDecimalAmount(totalTax);
    }

    public JournalResponseStatus postJournalEntry(CustomerJournalDto customerJournalDto) {

        JournalResponseStatus journalResponseStatus;
        String errors = null;
        try {
            log.info("postJournalEntry() invoked with payload: {}", objectMapper.writeValueAsString(customerJournalDto));

            ResponseEntity<String> customerJournalDtoResponse = customerJournalCreatorClient.createCustomerJournalEntry(customerJournalDto);

            JsonNode journalResponseNode = getJsonNode(customerJournalDtoResponse);

            log.info("postJournalEntry() received response: {}", customerJournalDtoResponse.getBody());

            String isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
            String errorMessage = journalResponseNode.has("ErrorMessage") ? "ErrorMessage" : "errorMessage";
            String value = journalResponseNode.has("Value") ? "Value" : "value";
            String transactionId = journalResponseNode.has("TransactionId") ? "TransactionId" : "transactionId";
            String journalTransactionId;

            if (journalResponseNode.get(isSuccessLabel).asBoolean()) {
                journalTransactionId = journalResponseNode.get(value).get(transactionId).asText();
                log.info("Journal posted successfully: Success code: {} Response Message Body: {}", customerJournalDtoResponse.getStatusCode(), customerJournalDtoResponse.getBody());
            } else {
                errors = journalResponseNode.get(errorMessage).asText();
                log.error("An error occurred while trying to post journal transaction: Exception details: {}", errors);
                throw new InternalErrorException("An error occurred while trying to post journal transaction: Exception details: " + errors);
            }
            journalResponseStatus = JournalResponseStatus.builder()
                    .transactionId(journalTransactionId)
                    .is_posting_success(journalResponseNode.get(isSuccessLabel).asBoolean())
                    .journal_response_body(journalResponseNode.toString())
                    .error_message(errors)
                    .build();

        } catch (Exception exception) {
            log.error("An error occurred while trying to post journal transaction: Exception details: {}", (StringUtils.isEmpty(errors) ? exception.getLocalizedMessage() : errors));
            throw new InternalErrorException("An error occurred while trying to post journal transaction: Exception details: " + (StringUtils.isEmpty(errors) ? exception.getLocalizedMessage() : errors));
        }
        return journalResponseStatus;
    }

    public void journalReversal(final String transactionId) {

        UserProfileDto userProfileDto = getCurrentUserProfile();
        String errors = null;
        int max_retries = 3;
        int retryCount = 0;
        Boolean isSuccess = Boolean.FALSE;
        Map<Integer, String> retrySequenceMap = Map.of(
                1,"1st",
                2,"2nd & last");
        try {

            JournalTransactionReversalDto journalReversalPayload = JournalTransactionReversalDto.builder()
                    .transactionId(transactionId)
                    .modifiedBy(userProfileDto.getUsername() != null ? userProfileDto.getUsername() : (userProfileDto.getFirstname() + " "+ userProfileDto.getLastname()))
                    .build();
            log.info("LoanDisbursementService | journalReversal | initiating journal reversal for transaction [transactionId = {}]", transactionId);
            String isSuccessLabel;
            JsonNode journalResponseNode = null;
            ResponseEntity<String> journalResponse = null;

            while ((retryCount < max_retries) &&  !isSuccess) {
                if (retryCount > 0) {
                    log.info("LoanDisbursementService | journalReversal | {} retry", retrySequenceMap.getOrDefault(retryCount, "1st"));
                }

                journalResponse = journalTransactionReversalClient.reverseJournalTransaction(journalReversalPayload);
                log.info("LoanDisbursementService | journalReversal | journal response: {}", journalResponse.getBody());
                journalResponseNode = getJsonNode(journalResponse);
                isSuccessLabel = journalResponseNode.has("IsSuccess") ? "IsSuccess" : "isSuccess";
                if (!journalResponseNode.get(isSuccessLabel).asBoolean()) {
                    log.error("LoanDisbursementService | journalReversal | journal transaction reversal failed for transaction [transactionId={}} | response Message Body: {}",
                            transactionId, journalResponse.getBody());
                } else {
                    isSuccess = Boolean.TRUE;
                    log.info("LoanDisbursementService | journalReversal | journal transaction {} successfully reversed Success code: {} Response Message Body: {}",
                            transactionId, journalResponse.getStatusCode(), journalResponse.getBody());
                }
                retryCount++;
            }
        } catch (Exception exception) {
            log.error("An error occurred while trying to reverse transaction: Exception details: {}", exception.getLocalizedMessage());
        }
    }

    private JsonNode getJsonNode(ResponseEntity<String> customerJournalDtoResponse) {
        JsonNode journalResponseNode;
        try {
            journalResponseNode = objectMapper.readTree(customerJournalDtoResponse.getBody());
        } catch (Exception exception) {
            throw new UnProcessableEntityException("An error occurred while " +
                    "reading journal response . Exception details: " + exception.getMessage());
        }
        return journalResponseNode;
    }

    private String getCustomerJournalString(Object customerJournal) {
        String customerJournalRequestString = "";
        try {
            customerJournalRequestString = objectMapper.writeValueAsString(customerJournal);
        } catch (JsonProcessingException exception) {
            log.error("Exception occurred while converting customerJournalDto Object to a json string" + exception.getMessage());
        }
        return customerJournalRequestString;
    }

    @SneakyThrows
    private boolean isEquityContributionFunded(LoanRequestModel loanRequest) {
        try {
            String accessToken = CommonUtil.getCurrentUserToken();
            ResponseEntity<AccountRetrieverResponseDto> accountdetails;
            //String disbursementAccount = loanRequest.getDisbursementAccountSource().equals(DisbursementAccountSourceEnum.CUSTOMER_REPAYMENT_ACCOUNT) ? loanRequest.getDisburseAcct() : loanRequest.getAcctNo();
            String disbursementAccount = loanRequest.getAcctNo();

            accountdetails = accountRetrieverClient.fetchAccountDetails(disbursementAccount, CommonUtil.prependBearerToAccessToken(accessToken));

            BigDecimal equityAmount = BigDecimal.valueOf(loanRequest.getEquityContribution().doubleValue()).setScale(DECIMAL_RESOLUTION, RoundingMode.HALF_UP);//loanRequest.getPrincipal().multiply(new BigDecimal(loanRequest.getEquityContribution()).divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));

            if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null ||
                    accountdetails.getBody().getValue().getClearedBalance() == null) {
                throw new UnProcessableEntityException("Exception occurred while processing the account balance. Account response is missing account balance attribute");
            }
            //validate if account has sufficient funds
            if (accountdetails.getBody().getValue().getClearedBalance().compareTo(equityAmount) < 0) {
                String msg = String.format("Insufficient balance. Equity contribution amount of %s. %s must be available in the customer primary account: %s to complete this transaction", loanRequest.getCurrency(), equityAmount, loanRequest.getAcctNo());
                log.info("LoanDisbursementService | validateEquityContributionAmount | MSG: {}", msg);
                throw new NotFoundException(msg);
            }
            return true;
        } catch (Exception e) {
            log.error("LoanDisbursementService | validateEquityContributionAmount | Exception: {}", e.getLocalizedMessage());
            throw new InternalErrorException("An error occurred while validating if equityContribution is funded. "+e.getLocalizedMessage());
        }
    }

    //sb - equityContribution
    /**
     * validate the type of disbursement:
     * 1. TO CUSTOMER PRIMARY ACCOUNT
     * {
     *  check if primary account is funded with equity contribution.
     *  If Ok, disburse the full principle amount to the customer primary account
     * }
     *
     * 2. OTHER CUSTOMER ACCOUNT
     *  Validate customer pri. A/C for equity contribution
     *  DR loanAccount with principle amount & CR customer pri. A/C
     *
     *  DR customer pri. A/C with principle + equity
     *  CR Disbursement A/C with principle + equity
     */
    private JournalResponseStatus transferEquityContributionAndPrincipalAmountToCustomerOtherAccount(LoanRequestModel loanRequest, List<CustomerJournalDto.CreditEntries> primaryCreditEntries, List<CustomerJournalDto.DebitEntries> primaryDebitEntries) {
        log.info("LoanDisbursementService | transferEquityContributionAmount |  initiating equity contribution deductions for loan request id [{}] ", loanRequest.getRequestId());
        JournalResponseStatus journalResponse = null;
        Optional<EquityContributionModel> equity = equityContributionRepository.findEquityByRequestId(loanRequest.getRequestId());
        if ((loanRequest.getEquityContribution() != null && loanRequest.getEquityContribution().intValue() > 0) && (equity.isEmpty() || !equity.get().isTransactionSuccess())
            //&& isDisbursementToOtherCustomerAccount(loanRequest)
        ) {
            try {
                BigDecimal equityAmount = BigDecimal.valueOf(loanRequest.getEquityContribution().doubleValue());//loanRequest.getPrincipal().multiply(new BigDecimal(loanRequest.getEquityContribution()).divide(new BigDecimal("100"), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));
                log.info("LoanDisbursementService | transferEquityContributionAmount | equityAmount: {}", equityAmount);

                BigDecimal totalDisbursementAmount = equityAmount.add(loanRequest.getPrincipal());
                CustomerJournalDto.CreditEntries creditEntry = CustomerJournalDto.CreditEntries.builder()
                        .creditAmount(roundBigDecimalAmount(totalDisbursementAmount))
                        .creditNarration("Equity contribution |  For Loan Request [" + loanRequest.getRequestId() + "] | Applied by customer : "
                                + loanRequest.getCustomerName() + " | Deducted from Account Number: "
                                + loanRequest.getRepaymentAcct())
                        .creditAccountNumber(loanRequest.getOtherAcctNo())
                        .build();

                CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
                        .debitAmount(roundBigDecimalAmount(totalDisbursementAmount))
                        .debitNarration("Equity contribution Deduction | Loan product applied : " + loanRequest.getProductName())
                        .debitAccountNumber(loanRequest.getAcctNo())
                        .build();
                primaryCreditEntries.add(creditEntry);
                primaryDebitEntries.add(debitEntry);
                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loanRequest.getCreatedBy())
                        .approvedBy(loanRequest.getReviewedBy())
                        .transactionCategory(TRANSACTION_CATEGORY)
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loanRequest.getInitiatorBranch())
                        .approvedByBranchCode(loanRequest.getReviewerBranch()) // need to change this
                        .thirdPartySource(SYSTEM_NAME)
                        .initiatedDate(getUTCDateTimeStamp())
                        .currencyCode(loanRequest.getCurrency())
                        .approvedDate(getUTCDateTimeStamp())
                        .valueDate(getUTCDateTimeStamp())
                        .loanContractId(loanRequest.getLoanAccount())
                        .isFuture(false)
                        .isCrossCurrency(true)
                        .creditEntries(primaryCreditEntries)
                        .debitEntries(primaryDebitEntries)
                        .build();

                log.info("LoanDisbursementService | transferEquityContributionAmount | customerJournalDto: {}",objectMapper.writeValueAsString(customerJournalDto));

                journalResponse = postJournalEntry(customerJournalDto);
                // logs the transaction in equity_contribution table
                EquityContributionModel equityContributionModel = new EquityContributionModel();
                equityContributionModel.setRequestId(loanRequest.getRequestId());
                equityContributionModel.setJournal_request_body(getCustomerJournalString(customerJournalDto));
                equityContributionModel.setJournal_response_body(journalResponse.getJournal_response_body());
                equityContributionModel.setDateCreated(LocalDateTime.now());
                equityContributionModel.setCreatedBy(SYSTEM_NAME);
                equityContributionModel.setCreatedById(loanRequest.getReviewedById());
                equityContributionModel.setTransactionSuccess(journalResponse.is_posting_success());
                equityContributionModel.setTransactionReversed(false);
                equityContributionModels.add(equityContributionModel);
                log.info("LoanDisbursementService | transferEquityContributionAmount | Equity Contribution Amount: {} | Principle Loan Amount: {} | Total Amount '{}' deducted successfully from customer's primary account '{}' and Credited to account '{}'.", equityAmount.setScale(2, RoundingMode.CEILING),
                        totalDisbursementAmount.subtract(equityAmount).setScale(2, RoundingMode.CEILING),
                        totalDisbursementAmount.setScale(2, RoundingMode.CEILING),loanRequest.getAcctNo(),loanRequest.getOtherAcctNo());

            } catch (Exception exception) {
                log.error("Exception occurred: Exception details " + exception.getLocalizedMessage());
                throw new InternalErrorException(exception.getLocalizedMessage());
            }
        }
        return journalResponse;
    }
}

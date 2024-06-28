package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.CommonUtil.findAccountLedgerByLedgerType;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.journal.CustomerJournalCreatorClient;
import com.bazaratech.seabaas.client.journal.JournalTransactionReversalClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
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
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;


@Service
@Slf4j
public class LoanDisbursementService {

    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final LoanDisbursementsRepository loanDisbursementsRepository;
    private final RetrieveProductDetails productDetails;
    private final CustomerJournalCreatorClient customerJournalCreatorClient;
    private final JournalTransactionReversalClient journalTransactionReversalClient;
    private final ObjectMapper objectMapper;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final TaxDetailRetriever taxDetailRetriever;
    private final ChargesAndTaxesRepository chargesAndTaxesRepository;
    private final EquityContributionRepository equityContributionRepository;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private List<CustomerJournalDto.CreditEntries> creditEntries;
    private List<CustomerJournalDto.DebitEntries> debitEntries;
    private Collection<ChargeAndTaxModel> chargeAndTaxModels;
    private AccountRetrieverClient accountRetrieverClient;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final EmailNotificationService emailNotificationService;
    private final InAppNotificationService inAppNotificationService;

    @Autowired
    public LoanDisbursementService(final LoanRepository loanRepository, LoanRestructuringRepository loanRestructuringRepository, final RetrieveProductDetails productDetails, final ChargeDetailRetriever chargeDetailsRetriever,
                                   final CustomerJournalCreatorClient customerJournalCreatorClient, final ObjectMapper objectMapper, final LoanRequestRepository loanRequestRepository,
                                   final TaxDetailRetriever taxDetailRetriever, final ChargesAndTaxesRepository chargesAndTaxesRepository, final AccountRetrieverClient accountRetrieverClient,
                                   final JournalTransactionReversalClient journalTransactionReversalClient, final EquityContributionRepository equityContributionRepository,
                                   final RetrieveUserDetailsService retrieveUserDetailsService, final LoanDisbursementsRepository loanDisbursementsRepository, LoanRepaymentScheduleService loanRepaymentScheduleService, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                   final EmailNotificationService emailNotificationService, final InAppNotificationService inAppNotificationService) {
        this.loanRepository = loanRepository;
        this.loanRestructuringRepository = loanRestructuringRepository;
        this.productDetails = productDetails;
        this.objectMapper = objectMapper;
        this.chargeDetailsRetriever = chargeDetailsRetriever;
        this.taxDetailRetriever = taxDetailRetriever;
        this.customerJournalCreatorClient = customerJournalCreatorClient;
        this.chargesAndTaxesRepository = chargesAndTaxesRepository;
        this.journalTransactionReversalClient = journalTransactionReversalClient;
        this.accountRetrieverClient = accountRetrieverClient;
        this.equityContributionRepository = equityContributionRepository;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.loanDisbursementsRepository = loanDisbursementsRepository;
        this.loanRequestRepository = loanRequestRepository;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.emailNotificationService = emailNotificationService;
        this.inAppNotificationService = inAppNotificationService;
    }

    public void disburseLoanToCustomer(LoanRequestModel loanRequest, Collection<LoanDisbursementModel> loanDisbursements, String accessToken, Map<String, String> loanMap,
                                       HttpServletRequest httpServletRequest, AuditMetaInfoDto auditMetaInfoDto) {

        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, accessToken);
        AccountEventEnum eventName = AccountEventEnum.Disbursement;
        UUID loanId = loanRequest.getLoanId();
        Collection<LoanDisbursementModel> updatedLoanDisbursementModels = new HashSet<>();
        creditEntries = new ArrayList<>();
        debitEntries = new ArrayList<>();
        chargeAndTaxModels = new HashSet<>();

        log.info("CorporateLoanDisbursementService | disburseLoanInTranchesToCustomer |  initiating tranches loanRequest disbursement for loanRequest id [{}] ", loanRequest.getLoanId());
        try {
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

            if (loanRequest.getStatus().equals(LoanStatus.APPROVED)) {
                transferEquityContributionAmount(loanRequest, accessToken);
            }

            loanDisbursements.stream()
                    .filter(disbursement -> (loanRequest.getStatus().equals(LoanStatus.APPROVED) || loanRequest.getStatus().equals(LoanStatus.DISBURSED)) && disbursement.getDisbursementStatus().equals(DisbursementStatusEnum.PENDING))
                    .filter(disbursement -> (loanRequest.getDisburseMethod().equals(DisbursementMethodEnum.ON_APPROVAL) && disbursement.getTranchId() == 1) ||
                            (LocalDate.now().isAfter(disbursement.getScheduledDisbursementDate().toLocalDate()) || disbursement.getScheduledDisbursementDate().toLocalDate().isEqual(LocalDate.now())))
                    .forEach(disbursement -> {

                        String recipientAccountNumber = isDisbursementToOtherCustomerAccount(loanRequest) ? loanRequest.getOtherAcctNo() : loanRequest.getDisburseAcct();
                        CustomerJournalDto.CreditEntries creditEntry = CustomerJournalDto.CreditEntries.builder()
                                .creditAmount(disbursement.getAmount().doubleValue())
                                .creditAccountNumber(recipientAccountNumber)
                                .creditNarration("Tranches Disbursement | For LoanRequest ID "+disbursement.getRequestId()+" | Loan amount: " + loanRequest.getCurrency() + ". " + disbursement.getAmount().doubleValue())
                                .build();

                        CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
                                .debitAmount(disbursement.getAmount().doubleValue())
                                .debitAccountNumber(loanRequest.getLoanAccount())
                                .debitNarration("Tranches Disbursement | For LoanRequest ID "+loanRequest.getRequestId()+" | Loan amount:" + loanRequest.getCurrency() + ". " + disbursement.getAmount().doubleValue() + " to customer:" + (isDisbursementToOtherCustomerAccount(loanRequest) ? loanRequest.getDisbursementAccountSource().name() : loanRequest.getCustomerName()) + " accountNumber: " + recipientAccountNumber)
                                .build();

                        creditEntries.add(creditEntry);
                        debitEntries.add(debitEntry);

                        auditMetaInfoDto.setDebitAccountLedgers(loanRequest.getLoanAccount());
                        auditMetaInfoDto.setCreditAccountLedgers(recipientAccountNumber);

                        disbursement.setCreatedById(userProfile.getId());
                        disbursement.setCreatedBy(userProfile.getUsername());
                        disbursement.setDateCreated(LocalDateTime.now());
                        updatedLoanDisbursementModels.add(disbursement);

                        // calculate and apply upfront charge deductions on loanRequest
                        applyUpfrontChargeDeductionsOnLoanDisbursed(loanDetailDto, disbursement, productResponseDto, eventName, accessToken);
                        // calculate and apply upfront tax deductions on loanRequest
                        applyUpfrontTaxDeductionsOnLoanDisbursed(loanDetailDto, disbursement, productResponseDto, eventName, accessToken);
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
                JournalResponseStatus journalStatusResponse = postJournalEntry(customerJournalDto);
                if (journalStatusResponse.is_posting_success()){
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
                        loanDisbursements.stream()
                                .forEach(disbursementModel -> {
                                    disbursementModel.setLoanId(finalLoanId);
                                    loanDisbursementsRepository.save(disbursementModel);
                                });

                        updateLoanRestructureWithLoanId(loanRequest, updatedLoanModel, userProfile);
                        loanRequest.setLoanId(updatedLoanModel.getLoanId());
                        loanRequest.setIsLoanRequest(false);
                        loanRequest.setIsLoanRecord(false);
                        loanRequest.setIsLoanDraft(false);
                        loanRequestRepository.save(loanRequest);

                        auditMetaInfoDto.setLoanAmount(loanModel.getPrincipal().toString());
                        auditMetaInfoDto.setLoanProduct(loanModel.getPrincipal().toString());
                        auditMetaInfoDto.setLoanEntryInformation(loanModel.getLoanId().toString());

                        //upon successful disbursement generate repayment schedule
                        generateRepaymentSchedule(updatedLoanModel.getLoanId(), accessToken, userProfile, loanMap, httpServletRequest);
                    }

                    Double totalDisbursedAmount;
                    if (loanId != null) {
                        // log transaction requests payloads and responses into the respective disbursements records & chargesAndTax records
                        updateAndSaveDisbursements(loanRequest, updatedLoanDisbursementModels, customerJournalRequestString, journalStatusResponse);
                        updateAndSaveChargesAndTaxes(loanRequest, customerJournalRequestString, journalStatusResponse);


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
                            inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_DISBURSEMENT_EVENT, userProfile,
                                    accessToken, true, loan.getLoanId());
                            emailNotificationService.sendLoanDisbursementEmailNotification(loan, totalDisbursedAmount, accessToken);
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
            log.error("LoanDisbursementService | disburseLoanInTranchesToCustomer | loanRequest disbursement error {}", exception);
            throw new InternalErrorException(exception.getMessage());
        }
    }

    private void updateAndSaveDisbursements(LoanRequestModel loanRequest, Collection<LoanDisbursementModel> updatedLoanDisbursementModels, String customerJournalRequestString,
                                            JournalResponseStatus journalStatusResponse) {
        updatedLoanDisbursementModels.stream()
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
        chargeAndTaxModels.stream()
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


    private void updateLoanRestructureWithLoanId(LoanRequestModel loanRequestModel, LoanModel loanModel, UserProfileDto userProfile){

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
    protected void generateRepaymentSchedule(UUID loanId, String accessToken, UserProfileDto userProfile, Map<String, String> loanMap, HttpServletRequest httpServletRequest) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, accessToken,httpServletRequest,userProfile, false);

        Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection = loanRepaymentScheduleRepository.findByLoanId(loanId);
        LocalDateTime dueDate = getLongestDueDateForLoanId(repaymentScheduleModelCollection, loanId);
        loanMap.put("MaturityDate", Timestamp.valueOf(dueDate).toString());

        Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
        if (loanOptional.isPresent()){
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
    private void transferEquityContributionAmount(LoanRequestModel loanRequest, String accessToken) {
        log.info("LoanDisbursementService | transferEquityContributionAmount |  initiating equity contribution deductions for loan request id [{}] ", loanRequest.getRequestId());
        JournalResponseStatus journalResponse;
        Optional<EquityContributionModel> equity = equityContributionRepository.findEquityByRequestId(loanRequest.getRequestId());
        if ((loanRequest.getEquityContribution() != null && loanRequest.getEquityContribution().intValue() > 0) && (equity.isEmpty() || !equity.get().isTransactionSuccess()) &&
                isDisbursementToOtherCustomerAccount(loanRequest)) {
            try {
                ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient.fetchAccountDetails(loanRequest.getRepaymentAcct(), CommonUtil.prependBearerToAccessToken(accessToken));
                Double equityAmount = (loanRequest.getPrincipal().doubleValue() * (loanRequest.getEquityContribution().doubleValue() / 100));

                if (accountdetails.getBody() == null || accountdetails.getBody().getValue() == null ||
                        accountdetails.getBody().getValue().getClearedBalance() == null) {
                    throw new UnProcessableEntityException("Exception occurred while processing the account balance. Account response is missing account balance attribute");
                }
                if (accountdetails.getBody().getValue().getClearedBalance() < equityAmount) {
                    String msg = String.format("Insufficient balance. Equity contribution amount of %s. %s must be available in the repayment account: %s to complete this transaction", loanRequest.getCurrency(), equityAmount, loanRequest.getRepaymentAcct());
                    log.info(msg);
                    throw new NotFoundException(msg);
                } else {

                    CustomerJournalDto.CreditEntries creditEntry = CustomerJournalDto.CreditEntries.builder()
                            .creditAmount(equityAmount)
                            .creditNarration("Equity contribution |  For Loan Request ["+loanRequest.getRequestId()+"] | Applied by customer : "
                                    + loanRequest.getCustomerName() + " | Deducted from Account Number: "
                                    + loanRequest.getRepaymentAcct())
                            .creditAccountNumber(loanRequest.getOtherAcctNo())
                            .build();

                    CustomerJournalDto.DebitEntries debitEntry = CustomerJournalDto.DebitEntries.builder()
                            .debitAmount(equityAmount)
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

    @Transactional
    public void applyUpfrontChargeDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanDisbursementModel loanDisbursement,
                                                            final ProductResponseDto productResponseDto,
                                                            AccountEventEnum eventName, final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                log.info("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | chargeAndTaxResponseDto | object: {}",new Gson().toJson(chargeAndTaxResponseDto));
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges) && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            double totalPayableCharge = calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), loanDisbursement.getAmount().doubleValue());

                            // If charge is > 0 then create a journal for the charge
                            if (totalPayableCharge > 0) {
                                log.info("LoanDisbursementService | applyUpfrontChargeDeductionsOnLoanDisbursed | totalPayableCharge | object: {}", new Gson().toJson(chargeResponseBodyDto));
                                String currency = chargeResponseBodyDto.getData().getCurrency();
                                String revenueLedger = findAccountLedgerByLedgerType(chargeResponseBodyDto.getData().getCharge_impacted_ledgers(), LedgerTypeEnum.Revenue).getLedger_code();
                                CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(totalPayableCharge)
                                        .creditNarration(eventName +" | Upfront charge [" + charge.getChargeName()
                                                + "]  | LoanRequest ID["+ loanDisbursement.getRequestId()+"] | on loan disbursement of " + currency + ". " + loanDisbursement.getAmount())
                                        .creditAccountNumber(revenueLedger)
                                        .build();

                                // create debit entry - that will later be posted to the journal
                                CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(totalPayableCharge)
                                        .debitNarration(eventName +" | Upfront charge deduction for [" + charge.getChargeName()
                                                + "] | LoanRequest ID["+ loanDisbursement.getRequestId()+"]| Of amount " + currency + ". " + loanDisbursement.getAmount())
                                        .debitAccountNumber(loanDetailDto.getDisbursementAcct())
                                        .build();

                                creditEntries.add(chargeCreditEntry);
                                debitEntries.add(chargeDebitEntry);

                                // create a chargeAndTax object representing the transaction that will later be logged into the database
                                ChargeAndTaxModel chargeModel = createChargeObjectAppendToCollections(loanDetailDto, loanDisbursement, charge, chargeResponseBodyDto, totalPayableCharge);
                                chargeAndTaxModels.add(chargeModel);

                                // if this charge is subject to tax, then calculate the tax amount and create a journal for each of the applicable tax.
                                chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                        .forEach((applicableTax) -> {

                                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), CommonUtil.prependBearerToAccessToken(accessToken));
                                            double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), totalPayableCharge);

                                            if (totalPayableTax > 0) {
                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                                        .creditAmount(totalPayableTax)
                                                        .creditNarration(eventName +"| Tax charge on charge [" + charge.getChargeName()
                                                                + "]  | LoanRequest ID["+ loanDisbursement.getRequestId()+"] | Of total charge amount of [" + taxResponseBodyDto.getData().getCurrency() + ". " + totalPayableCharge +
                                                                "] | on loan disbursement of amount " + taxResponseBodyDto.getData().getCurrency() + ". " + loanDisbursement.getAmount())
                                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                                        .build();

                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                                        .debitAmount(totalPayableTax)
                                                        .debitNarration(eventName +"| Tax charge on for Charge  [" + charge.getChargeName()+"]  |" +
                                                                " LoanRequest ID["+ loanDisbursement.getRequestId()+"] " +
                                                                "| Of of total amount of " + taxResponseBodyDto.getData().getCurrency() + ". " + totalPayableCharge)
                                                        .debitAccountNumber(revenueLedger)
                                                        .build();

                                                creditEntries.add(taxCreditEntry);
                                                debitEntries.add(taxDebitEntry);

                                                // create a tax object representing the transaction that will later be logged into the database
                                                ChargeAndTaxModel taxModel = createChargeObjectAppendToCollections(loanDetailDto, loanDisbursement, charge, taxResponseBodyDto, totalPayableTax);
                                                chargeAndTaxModels.add(taxModel);
                                            }
                                        });
                            }
                        });
            }
        }
    }

    @Transactional
    public void applyUpfrontTaxDeductionsOnLoanDisbursed(final LoanDetailDto loanDetailDto, final LoanDisbursementModel disbursementModel, final ProductResponseDto productResponseDto,
                                                         AccountEventEnum eventName, final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  Iterate through all applied tax, calculate the tax amount charged, create a journal and add to the customerJournalList
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName.name()))
                        .forEach((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            double totalPayableTax = calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), disbursementModel.getAmount().doubleValue());

                            // If totalPayableTax is > 0 then create a journal for the charge
                            if (totalPayableTax > 0) {
                                String currency = taxResponseBodyDto.getData().getCurrency();
                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries.builder()
                                        .creditAmount(totalPayableTax)
                                        .creditNarration(eventName +"| Tax charge for  [" + tax.getChargeName()+"]  |" +
                                                " Loan ID["+ loanDetailDto.getId()+"] | on loan disbursement of " + currency + ". " + disbursementModel.getAmount())
                                        .creditAccountNumber(taxResponseBodyDto.getData().getTax_impacted_ledgers().get(0).getLedger_code())
                                        .build();

                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries.builder()
                                        .debitAmount(totalPayableTax)
                                        .debitNarration(eventName +"| Tax charge for  [" + tax.getChargeName()+"]  |" +
                                                " Loan ID["+ loanDetailDto.getId()+"]")
                                        .debitAccountNumber(loanDetailDto.getDisbursementAcct())
                                        .build();

                                creditEntries.add(taxCreditEntry);
                                debitEntries.add(taxDebitEntry);

                                // create a chargeAndTax object representing the transaction that will later be logged into the database
                                ChargeAndTaxModel taxModel = createChargeObjectAppendToCollections(loanDetailDto, disbursementModel, tax, taxResponseBodyDto.getData(), totalPayableTax);
                                chargeAndTaxModels.add(taxModel);
                            }
                        });
            }
        }
    }

    private ChargeAndTaxModel createChargeObjectAppendToCollections(LoanDetailDto loanDetailDto, LoanDisbursementModel disbursementModel, ChargesTaxesPenaltyDto charge, Object chargeResponseBodyDto, Double totalPayableCharge) {

        ChargeAndTaxModel chargeModel = new ChargeAndTaxModel();
        chargeModel.setChargeType(charge.getChargeType());
        chargeModel.setName(charge.getChargeName());
        chargeModel.setChargeAmountType(charge.getChargeType());
        chargeModel.setCharge(totalPayableCharge);
        chargeModel.setPercentCharge(String.valueOf(charge.getChargeValue()));
        if (chargeResponseBodyDto instanceof ChargeResponseBodyDto) {
            chargeModel.setLedger(((ChargeResponseBodyDto) chargeResponseBodyDto).getData().getCharge_impacted_ledgers().get(0).getLedger_code());
        } else if (chargeResponseBodyDto instanceof TaxResponseBodyDto) {
            chargeModel.setLedger(((TaxResponseBodyDto) chargeResponseBodyDto).getData().getTax_impacted_ledgers().get(0).getLedger_code());
        }
        if (chargeResponseBodyDto instanceof ChargeResponseBodyDto) {
            chargeModel.setDescription("Upfront " + charge.getChargeName()
                    + " on loan disbursement");
        } else if (chargeResponseBodyDto instanceof TaxResponseBodyDto) {
            chargeModel.setDescription("Tax charge for :" + ((TaxResponseBodyDto) chargeResponseBodyDto).getData().getName());
        }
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

    public double getTotalTaxAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                   String eventName, double amount, final String accessToken) {

        double totalPayableTax = 0.00;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableTax = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes) && entry.getEvent().equalsIgnoreCase(eventName))
                        .mapToDouble((tax) -> {
                            TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            return calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                        }).sum();
            }
        }
        return totalPayableTax;
    }

    public double getTotalChargesAmountPerAccountEvent(final ProductResponseDto productResponseDto,
                                                       String eventName, double amount, final String accessToken) {

        double totalPayableCharges = 0.00;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                totalPayableCharges = chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .mapToDouble((charge) -> {
                            ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                            return calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), amount);
                        })
                        .sum();
            }
        }

        return totalPayableCharges;
    }

    public double getTotalTaxAppliedToChargesPerAccountEvent(final ProductResponseDto productResponseDto,
                                                             String eventName, double amount, final String accessToken) {

        double totalPayableTaxOnCharges = 0.00;
        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {

                for (ChargesTaxesPenaltyDto charge : chargeAndTaxResponseDto.getChargesTaxesPenalties()) {
                    if (charge.getApplicableType().equals(ChargeAndTaxApplicableType.Charges) && charge.getEvent().equalsIgnoreCase(eventName)) {
                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));

                        totalPayableTaxOnCharges = chargeResponseBodyDto.getData().getCharge_applicable_taxes().stream()
                                .mapToDouble((applicableTax) -> {
                                    TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(applicableTax.getTax_id(), CommonUtil.prependBearerToAccessToken(accessToken));
                                    return calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                                }).sum();
                    }
                }
            }
        }
        return totalPayableTaxOnCharges;
    }

    public Double calculateTotalPayableChargesOnLoan(Collection<ChargeResponseBodyDto.ResponseData.ChargeValue> chargeValues, Double principleAmount) {
        log.info("calculateTotalPayableChargesOnLoan() invoked");

        double totalCharge = 0.0000;

        for (ChargeResponseBodyDto.ResponseData.ChargeValue chargeValue : chargeValues) {
            String chargeType = chargeValue.getCharge_type().toLowerCase();
            ChargeType applicableAmountType = chargeValue.getCharge_amount_type();
            switch (chargeType) {
                case FIXED_CHARGE_TYPE -> {
                    double percentageValue = Double.parseDouble(chargeValue.getCharge_amount()) / 100;
                    double perIntervalChargeAmount = Double.parseDouble(chargeValue.getCharge_interval_value());
                    if (applicableAmountType.equals(ChargeType.Percent)) {

                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = (int) (principleAmount / perIntervalChargeAmount);
                            totalCharge += IntStream.range(0, totalIntervals)
                                    .mapToDouble(interval -> perIntervalChargeAmount * percentageValue)
                                    .sum();

                            totalCharge += (principleAmount % perIntervalChargeAmount) * percentageValue;
                        } else {
                            totalCharge += percentageValue * principleAmount;
                        }
                    } else {
                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = (int) (principleAmount / perIntervalChargeAmount);
                            totalCharge += totalIntervals * perIntervalChargeAmount;
                        } else {
                            totalCharge += Double.parseDouble(chargeValue.getCharge_amount());
                        }
                    }
                }
                case VARIABLE_CHARGE_TYPE -> {
                    if (principleAmount <= Double.parseDouble(chargeValue.getMinimum_transaction_value())) {
                        continue;
                    }

                    double perIntervalChargeAmount = Double.parseDouble(chargeValue.getCharge_interval_value());
                    double maximum_transaction_value = Double.parseDouble(chargeValue.getMaximum_transaction_value());
                    double minimum_transaction_value = Double.parseDouble(chargeValue.getMinimum_transaction_value());
                    if (applicableAmountType.equals(ChargeType.Percent)) {
                        double percentageValue = Double.parseDouble(chargeValue.getCharge_amount()) / 100;
                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = 0;
                            if (principleAmount > maximum_transaction_value) {
                                totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalChargeAmount);
                            } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalChargeAmount);
                            }
                            totalCharge += IntStream.range(0, totalIntervals)
                                    .mapToDouble(interval -> minimum_transaction_value * percentageValue)
                                    .sum();
                        } else {
                            totalCharge += percentageValue * (maximum_transaction_value - minimum_transaction_value);
                        }
                    } else {

                        if (chargeValue.isCharge_interval()) {
                            int totalIntervals = 0;
                            if (principleAmount > maximum_transaction_value) {
                                totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalChargeAmount);
                            } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalChargeAmount);
                            }
                            totalCharge += totalIntervals * Double.parseDouble(chargeValue.getCharge_amount());
                        } else {
                            totalCharge += Double.parseDouble(chargeValue.getCharge_amount());
                        }
                    }
                }
                case COMPARE_CHARGE_TYPE -> {
                    double percentageValue = Double.parseDouble(chargeValue.getCompare_charge_percentage_value()) / 100;
                    double chargeAmount = Double.parseDouble(chargeValue.getCompare_charge_currency_value());
                    double computedPercentageCharge = (percentageValue * principleAmount);
                    if (chargeValue.getCompare_charge_parameter().equalsIgnoreCase(LARGEST_OF_COMPARE_PARAMETER)) {
                        totalCharge += Math.max(computedPercentageCharge, chargeAmount);
                    } else {
                        totalCharge += Math.min(computedPercentageCharge, chargeAmount);
                    }
                }
            }
        }
        return totalCharge;
    }


    public Double calculateTotalPayableTaxChargeOnLoan(Collection<TaxResponseBodyDto.TaxData.TaxValue> applicableTaxValues, Double principleAmount) {
        log.info("calculateTotalPayableTaxChargeOnLoan() invoked");

        double totalTax = 0.0000;

        for (TaxResponseBodyDto.TaxData.TaxValue taxValue : applicableTaxValues) {
            if(taxValue.getTax_amount() != null) {
                String taxType = taxValue.getTax_type().toLowerCase();
                ChargeType applicableAmountType = taxValue.getTax_amount_type();
                switch (taxType) {
                    case FIXED_TAX_TYPE -> {
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            double percentageValue = Double.parseDouble(taxValue.getTax_amount()) / 100;

                            if (taxValue.isTax_interval()) {
                                double perIntervalTaxAmount = taxValue.getTax_interval_value() != null ? Double.parseDouble(taxValue.getTax_interval_value()) : 0.0;
                                int totalIntervals = (int) (principleAmount / perIntervalTaxAmount);
                                totalTax += IntStream.range(0, totalIntervals)
                                        .mapToDouble(interval -> perIntervalTaxAmount * percentageValue)
                                        .sum();

                                totalTax += (principleAmount % perIntervalTaxAmount) * percentageValue;
                            } else {
                                totalTax += percentageValue * principleAmount;
                            }
                        } else {
                            if (taxValue.isTax_interval()) {
                                double perIntervalTaxAmount =  taxValue.getTax_interval_value() != null ? Double.parseDouble(taxValue.getTax_interval_value()) : 0.0;
                                int totalIntervals = (int) (principleAmount / perIntervalTaxAmount);
                                totalTax += totalIntervals * perIntervalTaxAmount;
                            } else {
                                totalTax += Double.parseDouble(taxValue.getTax_amount());
                            }
                        }
                    }
                    case VARIABLE_TAX_TYPE -> {
                        if (principleAmount <= (taxValue.getMinimum_transaction_value() != null ? Double.parseDouble(taxValue.getMinimum_transaction_value()) : 0.0)) {
                            continue;
                        }

                        double perIntervalTaxAmount = Double.parseDouble(taxValue.getTax_amount());
                        double maximum_transaction_value = taxValue.getMaximum_transaction_value() != null ? Double.parseDouble(taxValue.getMaximum_transaction_value()) : 0.0;
                        double minimum_transaction_value = taxValue.getMinimum_transaction_value() != null ? Double.parseDouble(taxValue.getMinimum_transaction_value()) : 0.0;
                        if (applicableAmountType.equals(ChargeType.Percent)) {
                            double percentageValue = Double.parseDouble(taxValue.getTax_amount()) / 100;
                            if (taxValue.isTax_interval()) {
                                int totalIntervals = 0;
                                if (principleAmount > maximum_transaction_value) {
                                    totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalTaxAmount);
                                } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                    totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalTaxAmount);
                                }
                                totalTax += IntStream.range(0, totalIntervals)
                                        .mapToDouble(interval -> minimum_transaction_value * percentageValue)
                                        .sum();
                            } else {
                                totalTax += percentageValue * (maximum_transaction_value - minimum_transaction_value);
                            }
                        } else {

                            if (taxValue.isTax_interval()) {
                                int totalIntervals = 0;
                                if (principleAmount > maximum_transaction_value) {
                                    totalIntervals = (int) ((maximum_transaction_value - minimum_transaction_value) / perIntervalTaxAmount);
                                } else if ((principleAmount > minimum_transaction_value) && (principleAmount < maximum_transaction_value)) {
                                    totalIntervals = (int) ((principleAmount - minimum_transaction_value) / perIntervalTaxAmount);
                                }
                                totalTax += totalIntervals * perIntervalTaxAmount;
                            } else {
                                totalTax += Double.parseDouble(taxValue.getTax_amount());
                            }
                        }
                    }
                    case COMPARE_TAX_TYPE -> {
                        double percentageValue = (taxValue.getCompare_tax_percentage_value() != null ? Double.parseDouble(taxValue.getCompare_tax_percentage_value()) : 0.0) / 100;
                        double computedPercentageCharge = (percentageValue * principleAmount);
                        totalTax += Math.max(computedPercentageCharge, Double.parseDouble(taxValue.getTax_amount()));
                    }
                }
            }
        }
        return totalTax;
    }

    /**
     * Creates a journal entry on /postJournal API endpoint
     *
     * @param customerJournalDto - the journal object to be sent as payload
     */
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
}

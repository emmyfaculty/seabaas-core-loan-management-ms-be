package com.bazaratech.seabaas.corporate.services;

import com.bazaratech.seabaas.client.account.AccountResponseDto;
import com.bazaratech.seabaas.client.account.AccountRetrieverClient;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.models.CorporateEODRecordModel;
import com.bazaratech.seabaas.corporate.models.CorporateLoanModel;
import com.bazaratech.seabaas.corporate.models.CorporateLoanRepaymentScheduleModel;
import com.bazaratech.seabaas.corporate.repository.CorporateEODRecordRepository;
import com.bazaratech.seabaas.corporate.repository.CorporateLoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.corporate.repository.CorporateLoanRepository;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.repository.EODRecordRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static com.bazaratech.seabaas.constants.Constants.SYSTEM_NAME;
import static com.bazaratech.seabaas.constants.Constants.TRANSACTION_CATEGORY;
import static com.bazaratech.seabaas.constants.Constants.TRANSACTION_SOURCE;
import static com.bazaratech.seabaas.constants.Constants.TRANSACTION_SUBSOURCE;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
public class CorporateEODService {
    private final CorporateLoanRepository loanRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final CorporateLoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final CorporateEODRecordRepository eodRecordRepository;
    private final CorporateLoanDisbursementService loanDisbursementService;
    private final RetrieveProductDetails productDetails;
    private final AccountRetrieverClient accountRetrieverClient;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    LocalDateTime startTime = LocalDateTime.now();

    private String EodStatus = "";
    private String EodMessage = "";
    private String EodDumoData = "";
    private UUID CurrentLoanId = null;
    private JournalResponseStatus journalResponseStatus;

    public CorporateEODService(CorporateLoanRepository loanRepository, CorporateLoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                               CorporateEODRecordRepository eodRecordRepository, CorporateLoanDisbursementService loanDisbursementService,
                               AccountRetrieverClient accountRetrieverClient, RetrieveProductDetails productDetails, SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodRecordRepository = eodRecordRepository;
        this.loanDisbursementService = loanDisbursementService;
        this.productDetails = productDetails;
        this.accountRetrieverClient = accountRetrieverClient;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
    }

    @Async
    // @Scheduled(cron = "${job.schedules.loan-disbursement-cron}") // run midnight
    // every day

    public String runEODService(HttpServletRequest httpServletRequest, String accessToken, UserProfileDto userProfile) {
        startTime = LocalDateTime.now();
        log.info("EodActivitiesService | STARTED");

        updateLoanRepaymentStatus(accessToken);
        processScheduledDisbursement(accessToken);
        processDisbursedLoans(accessToken);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,accessToken,userProfile,httpServletRequest, null,""
                ,startTime,"run-corporate-eod-service");
        //log.info("EODService | runEODService | AuditLog Response: {}", new Gson().toJson(responseDto));
        return EodMessage;

    }

    private void updateLoanRepaymentStatus(String accessToken) {
        loanRepaymentScheduleRepository
                .findAllUnpaidSchedules()
                .forEach(schedule -> {

                    if (schedule.getGracePeriod() != null) {

                        if (schedule.getGracePeriod().isBefore(LocalDateTime.now())) {
                            schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
                            loanRepaymentScheduleRepository.save(schedule);

                            log.info("CorporateEodActivitiesService | SCHEDULE SET TO DUE | LOAN ID [" + schedule.getLoanId()
                                    + "]"
                                    + " | SCHEDULE ID [" + schedule.getId() + "]");

                        } else if (schedule.getGracePeriod().isBefore(LocalDateTime.now().minusDays(1))) {
                            schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
                            processPenalties(accessToken, schedule);

                            log.info("CorporateEodActivitiesService | SCHEDULE SET TO LATE | LOAN ID [" + schedule.getLoanId()
                                    + "]"
                                    + " | SCHEDULE ID [" + schedule.getId() + "]");
                        }

                    }
                });

    }

    private void processPenalties(String accessToken, CorporateLoanRepaymentScheduleModel schedule) {

        CorporateLoanModel loan = loanRepository.findById(schedule.getLoanId()).get();
        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(), accessToken);

        if (productResponseDto.getResponseData().isHasPenalty()) {
            log.info("EodActivitiesService | CALCULATING LATE PENALTIES | LOAN ID [" + schedule.getLoanId() + "]"
                    + " | SCHEDULE ID [" + schedule.getId() + "]");

            // calculate penalty
            if (schedule.getInterestAccrued() != null) {
                Double penalty = (productResponseDto.getResponseData().getChargeAndTaxResponse().getInterestRate()
                        / 100) * schedule.getInterestAccrued();
                schedule.setPenalty(penalty);
                loanRepaymentScheduleRepository.save(schedule);

                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                        productResponseDto.getResponseData().getAccountingEntry(),
                        AccountEventEnum.PenaltyAccrual);

                postPenaltyAccuralJournal(loan, penalty, accessToken, accountingEntry.get());

            }

        } else {
            loanRepaymentScheduleRepository.save(schedule);
        }

    }

    private void processScheduledDisbursement(String accessToken) {
        loanRepository
                .findAllByStatusAndDisburseMethod(LoanStatus.APPROVED,
                        DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)
                .stream()
                .filter(loan -> ((loan.getDisburseDate().compareTo(new Timestamp(System.currentTimeMillis())) <= 0) || isAnyTranchDisbusementDue(loan)))
                .forEach(loan -> {
                    log.info("Processing Loan disbursement for Loan ID [" + loan.getLoanId() + "]");

                    try {
                        if (loan.isTranchesEnabled()) {
                            loan.getDisbursementTranches().stream().filter(tranch -> (tranch.getScheduledDisbursementDate().isEqual(LocalDate.now())) && !tranch.isDisbursed())
                                    .forEach(tranch -> {
                                        loanDisbursementService.disburseLoanInTranchesToCustomer(loan, accessToken);
                                    });
                        } else {
                            loanDisbursementService.disburseLoanToCustomer(loan, accessToken);
                        }
                    } catch (Exception e) {
                        log.error(
                                "EodActivitiesService | Error calculating interest for loan ID [" + loan.getLoanId()
                                        + "]",
                                e);
                        return;
                    }

                });
    }

    private boolean isAnyTranchDisbusementDue(CorporateLoanModel loan) {
        return (loan.isTranchesEnabled() && loan.getDisbursementTranches() != null && loan.getDisbursementTranches().stream().anyMatch(tranch -> (tranch.getScheduledDisbursementDate().isEqual(LocalDate.now())) && !tranch.isDisbursed()));
    }

    private void processDisbursedLoans(String accessToken) {

        loanRepository.findAllByStatus(LoanStatus.DISBURSED).forEach(loan -> {

            Optional<CorporateEODRecordModel> eodRecordOptional = eodRecordRepository.findByLoanIdAndRunDateAndStatus(
                    loan.getLoanId(), LocalDateTime.now().toLocalDate(), "SUCCESS");

            if (eodRecordOptional.isPresent()) {
                log.info("EodActivitiesService | skipped : {} | EOD already run for today", loan.getLoanId());
                return;
            }

            try {
                calculateInterestAccured(loan, accessToken);
            } catch (Exception e) {
                log.error(
                        "EodActivitiesService | Error calculating interest for loan ID [" + loan.getLoanId() + "]",
                        e);

                EodStatus = "FAILED";
                EodMessage = "EodActivitiesService | Error calculating interest for loan ID [" + loan.getLoanId()
                        + "] ";
                EodDumoData = e.getMessage();
                CurrentLoanId = loan.getLoanId();

                CorporateEODRecordModel eodRecord = new CorporateEODRecordModel();
                eodRecord.setLoanId(CurrentLoanId);
                eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                eodRecord.setCreatedAt(LocalDateTime.now());
                eodRecord.setStatus(EodStatus);
                eodRecord.setMessage(EodMessage);
                eodRecord.setDataDump(EodDumoData);
                eodRecord.setApprovedBy("SYSTEM");
                eodRecord.setApprovedById(null);

                eodRecordRepository.save(eodRecord);

                return;
            }

            try {
                processRepayment(loan, accessToken);

                CorporateEODRecordModel eodRecord = new CorporateEODRecordModel();
                eodRecord.setLoanId(CurrentLoanId);
                eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                eodRecord.setCreatedAt(LocalDateTime.now());
                eodRecord.setStatus(EodStatus);
                eodRecord.setMessage(EodMessage);
                eodRecord.setDataDump(EodDumoData);
                eodRecord.setApprovedBy("SYSTEM");
                eodRecord.setApprovedById(null);

                eodRecordRepository.save(eodRecord);

            } catch (Exception e) {
                EodStatus = "FAILED";
                EodMessage = "EodActivitiesService | Error porcessing repayment for loan ID [" + loan.getLoanId()
                        + "] ";
                EodDumoData = e.getMessage();
                CurrentLoanId = loan.getLoanId();

                log.error("EodActivitiesService | Error processing repayment for loan ID [" + loan.getLoanId() + "]",
                        e);

                CorporateEODRecordModel eodRecord = new CorporateEODRecordModel();
                eodRecord.setLoanId(CurrentLoanId);
                eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                eodRecord.setCreatedAt(LocalDateTime.now());
                eodRecord.setStatus(EodStatus);
                eodRecord.setMessage(EodMessage);
                eodRecord.setDataDump(EodDumoData);
                eodRecord.setApprovedBy("SYSTEM");
                eodRecord.setApprovedById(null);

                eodRecordRepository.save(eodRecord);
                return;
            }

        });

    }

    private void processRepayment(CorporateLoanModel loan, String accessToken) {

        log.info("EodActivitiesService | Processing repayment for loan ID [{}]", loan.getLoanId());

        List<CorporateLoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanId(loan.getLoanId());

        EodStatus = "SUCCESS";
        EodMessage = "EodActivitiesService | EOD run successfully for loan ID [" + loan.getLoanId() + "]";
        EodDumoData = null;
        CurrentLoanId = loan.getLoanId();

        loanRepaymentSchedule.forEach(schedule -> {
            boolean isDue = schedule.getDueDate().isBefore(LocalDateTime.now());
            // log.info("EodActivitiesService | check for filtering [{}] ", isDue);

            if (!isDue) {
                return;
            }

            if (schedule.getPaymentStatus() != LoanRepaymentStatus.PAID) {

                ResponseEntity<AccountResponseDto> accountdetails = accountRetrieverClient
                        .fetchAccountDetails(loan.getRepaymentAcct());

                if (Objects.requireNonNull(accountdetails.getBody()).getValue().getClearedBalance() == null
                        || accountdetails.getBody().getValue().getClearedBalance() < 1) {

                    log.info("EodActivitiesService | skipped : {} | Insufficient balance in customer account",
                            loan.getRepaymentAcct());

                    EodStatus = "FAILED";
                    EodMessage = "Insufficient balance in customer account " + loan.getRepaymentAcct() + " | balance "
                            + accountdetails.getBody().getValue().getClearedBalance();
                    EodDumoData = accountdetails.getBody().toString();

                    return;
                } else {

                    Double amountPayable = accountdetails.getBody().getValue().getClearedBalance()
                            - accountdetails.getBody().getValue().getMinBalance();

                    Double totalOwed = schedule.getTotalAmount();
                    Double totalInterestOwed = schedule.getInterest();
                    Double totalPrincipalOwed = schedule.getPrincipal();
                    Double totalPenalty = 0.0;

                    if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                        totalOwed = schedule.getTotalAmount() - schedule.getTotalAmountPaid();
                        totalInterestOwed = schedule.getInterest() - schedule.getInterestPaid();
                        totalPrincipalOwed = schedule.getPrincipal() - schedule.getPrincipalPaid();
                    }

                    if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {
                        totalPenalty = schedule.getPenalty() - schedule.getPenaltyPaid();
                    }

                    log.info("EodActivitiesService | Loan ID [{}] | Interest [{}] | Principal [{}]",
                            loan.getLoanId(), totalInterestOwed, totalPrincipalOwed);

                    if (totalPenalty > 0) {
                        totalOwed = totalOwed + totalPenalty;
                    }

                    if (totalOwed < amountPayable) {
                        try {
                            postInterestPaymentJournal(loan, totalInterestOwed, accessToken);
                            postPrincipalPaymentJournal(loan, totalPrincipalOwed, accessToken);

                            if (totalPenalty > 0) {
                                postPenaltyPaymentJournal(loan, totalPenalty, accessToken);
                            }

                            schedule.setTotalAmountPaid(schedule.getTotalAmount());
                            schedule.setInterestPaid(schedule.getInterest());
                            schedule.setPrincipalPaid(schedule.getPrincipal());
                            schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
                            loanRepaymentScheduleRepository.save(schedule);
                        } catch (Exception e) {
                            log.error("EodActivitiesService | Error paying interest for loan ID ["
                                    + loan.getLoanId() + "]", e);

                            EodStatus = "FAILED";
                            EodMessage = "EodActivitiesService | Error paying interest for loan ID ["
                                    + loan.getLoanId() + "]";
                            EodDumoData = accountdetails.getBody().toString();

                            throw e;
                        }
                    } else {

                        if (amountPayable > totalInterestOwed) {
                            amountPayable = amountPayable - totalInterestOwed;

                            try {
                                postInterestPaymentJournal(loan, totalInterestOwed, accessToken);
                                postPrincipalPaymentJournal(loan, amountPayable, accessToken);

                                schedule.setTotalAmountPaid(amountPayable);
                                schedule.setInterestPaid(totalInterestOwed);
                                schedule.setPrincipalPaid(amountPayable);
                                schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
                                loanRepaymentScheduleRepository.save(schedule);

                            } catch (Exception e) {
                                log.error(
                                        "EodActivitiesService | Error paying interest and principal for loan ID ["
                                                + loan.getLoanId() + "]",
                                        e);

                                EodStatus = "FAILED";
                                EodMessage = "EodActivitiesService | Error paying interest for loan ID ["
                                        + loan.getLoanId() + "]";
                                EodDumoData = accountdetails.getBody().toString();

                                throw e;
                            }

                        } else {
                            try {
                                postInterestPaymentJournal(loan, amountPayable, accessToken);

                                schedule.setTotalAmountPaid(amountPayable);
                                schedule.setInterestPaid(amountPayable);
                                schedule.setPrincipalPaid(0.0);
                                schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
                                loanRepaymentScheduleRepository.save(schedule);

                            } catch (Exception e) {
                                log.error(
                                        "EodActivitiesService | Error paying interest and principal for loan ID ["
                                                + loan.getLoanId() + "]",
                                        e);

                                EodStatus = "FAILED";
                                EodMessage = "EodActivitiesService | Error paying interest for loan ID ["
                                        + loan.getLoanId() + "]";
                                EodDumoData = accountdetails.getBody().toString();

                                throw e;
                            }
                        }

                    }
                }
            }

        });

    }

    private void postInterestPaymentJournal(CorporateLoanModel loan, Double amountPaid, String accessToken) {

        log.info("EodActivitiesService | Processing interest payment for Approver branch [{}]",
                loan.getReviewerBranch());

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    accessToken);

            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(loan.getRepaymentAcct())
                    .debitNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                    .creditNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("EodActivitiesService | Interest payment journal posted | ",
                    journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("EodActivitiesService | Error processing interest payment | " + amountPaid + " ", e);
            throw e;
        }

    }

    private void postPenaltyAccuralJournal(CorporateLoanModel loan, Double penalty, String accessToken,
            AccountingEntryDto accountingEntry) {

        try {
            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.getDebitLedger().getAccountNumber())
                    .debitNarration("Penalty Accrual | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(penalty)
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.getCreditLedger().getAccountNumber())
                    .creditNarration("Penalty Accrual | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(penalty)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("EodActivitiesService | Penalty accrual journal posted | ", response);
        } catch (Exception e) {
            log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);
            throw e;
        }
    }

    private void postPenaltyPaymentJournal(CorporateLoanModel loan, Double penalty, String accessToken) {

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    accessToken);
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PenaltyRepayment);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(loan.getRepaymentAcct())
                    .debitNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(penalty)
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                    .creditNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(penalty)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("EodActivitiesService | Penalty accrual journal posted | ", response);
        } catch (Exception e) {
            log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);
            throw e;
        }
    }

    private void postPrincipalPaymentJournal(CorporateLoanModel loan, Double amountPaid, String accessToken) {
        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    accessToken);
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PrincipalRepayment);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(loan.getRepaymentAcct())
                    .debitNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                    .debitAmount(amountPaid)
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                    .creditNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getCreatedBy())
                    .approvedBy(loan.getReviewedBy())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("EodActivitiesService | Interest principal payment journal posted | ",
                    journalResponseStatus.getJournal_response_body());
        } catch (Exception e) {
            log.error("EodActivitiesService | Error processing principal payment | " + amountPaid + " ", e);
            throw e;
        }

    }

    public void interestAccrualOnDisbursment(CorporateLoanModel loan, String accessToken) {

        List<CorporateLoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanId(loan.getLoanId());
        loanRepaymentSchedule.forEach(schedule -> {
            schedule.setInterestAccrued(schedule.getInterest());
            loanRepaymentScheduleRepository.save(schedule);

            try {
                // get loan product accounting entry details
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                        accessToken);

                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                        productResponseDto.getResponseData().getAccountingEntry(),
                        AccountEventEnum.InterestAccrual);

                CreditEntries creditEntries = CreditEntries.builder()
                        .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                        .creditNarration("Interest Accrued | Loan ID [" + loan.getLoanId() + "]")
                        .creditAmount(schedule.getInterest())
                        .build();

                DebitEntries debitEntries = DebitEntries.builder()
                        .debitAccountNumber(accountingEntry.get().getDebitLedger().getAccountNumber())
                        .debitNarration("Interest Accrued | Loan ID [" + loan.getLoanId() + "]")
                        .debitAmount(schedule.getInterestAccrued())
                        .build();

                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loan.getCreatedBy())
                        .approvedBy(loan.getReviewedBy())
                        .transactionCategory(TRANSACTION_CATEGORY)
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loan.getInitiatorBranch())
                        .approvedByBranchCode(loan.getReviewerBranch())
                        .thirdPartySource(SYSTEM_NAME)
                        .currencyCode(loan.getCurrency())
                        .approvedDate(getUTCDateTimeStamp())
                        .initiatedDate(getUTCDateTimeStamp())
                        .valueDate(getUTCDateTimeStamp())
                        .creditEntries(List.of(creditEntries))
                        .debitEntries(List.of(debitEntries))
                        .build();

                // Post Journal accrued to customer account
                journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
                log.info("EodActivitiesService | Interest accured on disbusment journal posted | ",
                        journalResponseStatus.getJournal_response_body());
            } catch (Exception e) {
                log.error("Error processing payment", e);
                return;
            }
        });
    }

    public void calculateInterestAccured(CorporateLoanModel loan, String accessToken) {
        // calculate interest accured for the day

        log.info("EodActivitiesService | calculating Interest accured for loan | Loan ID: {}", loan.getLoanId());
        List<CorporateLoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanIdOrderByDueDateAsc(loan.getLoanId());

        int i = 0;
        while (i < loanRepaymentSchedule.size()) {

            i++; // increment i
            Double totalAccuredInterest = 0.0;

            if(loanRepaymentSchedule.get(i).getInterestAccrued()==null || loanRepaymentSchedule.get(i).getInterestAccrued()==0.0){
                totalAccuredInterest = 0.0;
            }

            // calculate interest accrued for the day
            if (loanRepaymentSchedule.get(i).getPaymentStatus() == LoanRepaymentStatus.PAID) {
                return;
            }

            if (loanRepaymentSchedule.get(i).getInterest() == null
                    || loanRepaymentSchedule.get(i).getInterest() == 0.0) {
                return;
            }

            if (totalAccuredInterest.equals(loanRepaymentSchedule.get(i).getInterest())) {
                return;
            }

            LocalDate thisDueDate = loanRepaymentSchedule.get(i).getDueDate().toLocalDate();
            int monthLength = thisDueDate.lengthOfMonth();
            int day = thisDueDate.getDayOfMonth();

            Double accruedInterest = (loanRepaymentSchedule.get(i).getInterest() / monthLength) * day;

            loanRepaymentSchedule.get(i).setInterestAccrued(accruedInterest);
            loanRepaymentScheduleRepository.save(loanRepaymentSchedule.get(i));

            log.info(
                    "EodActivitiesService | calculated Interest accured for loan | Loan ID: {} | Interest [{}]",
                    loan.getLoanId(), accruedInterest);

            try {
                // get loan product accounting entry details
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(
                        loan.getProductId(), accessToken);

                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                        productResponseDto.getResponseData().getAccountingEntry(),
                        AccountEventEnum.InterestAccrual);

                CreditEntries creditEntries = CreditEntries.builder()
                        .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                        .creditNarration("Interest Accrued | Loan ID [" + loan.getLoanId() + "]")
                        .creditAmount(accruedInterest)
                        .build();

                DebitEntries debitEntries = DebitEntries.builder()
                        .debitAccountNumber(accountingEntry.get().getDebitLedger().getAccountNumber())
                        .debitNarration("Interest Accrued | Loan ID [" + loan.getLoanId() + "]")
                        .debitAmount(accruedInterest)
                        .build();

                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loan.getCreatedBy())
                        .approvedBy(loan.getReviewedBy())
                        .transactionCategory(TRANSACTION_CATEGORY)
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loan.getInitiatorBranch())
                        .approvedByBranchCode(loan.getReviewerBranch())
                        .thirdPartySource(SYSTEM_NAME)
                        .currencyCode(loan.getCurrency())
                        .approvedDate(getUTCDateTimeStamp())
                        .initiatedDate(getUTCDateTimeStamp())
                        .valueDate(getUTCDateTimeStamp())
                        .creditEntries(List.of(creditEntries))
                        .debitEntries(List.of(debitEntries))
                        .build();

                // Post Journal accrued to customer account
                journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
                log.info("EodActivitiesService | Interest accured journal posted | {}",
                        journalResponseStatus.getJournal_response_body());

                break;

            } catch (Exception e) {
                log.error("Error accruing loans", e);
                throw e;
            }

        }

    }

}

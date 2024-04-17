package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.account.AccountResponseDto;
import com.bazaratech.seabaas.client.account.AccountRetrieverClient;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.InterestAccrualOptionEnum;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.EODRecordRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class EODService {
    private final LoanRepository loanRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private EODRecordRepository eodRecordRepository;
    private LoanDisbursementService loanDisbursementService;
    private RetrieveProductDetails productDetails;
    private AccountRetrieverClient accountRetrieverClient;

    public EODService(LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
            EODRecordRepository eodRecordRepository, LoanDisbursementService loanDisbursementService,
            AccountRetrieverClient accountRetrieverClient, RetrieveProductDetails productDetails) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodRecordRepository = eodRecordRepository;
        this.loanDisbursementService = loanDisbursementService;
        this.productDetails = productDetails;
        this.accountRetrieverClient = accountRetrieverClient;
    }

    @SuppressWarnings("null")
    @Async
    // @Scheduled(cron = "${job.schedules.loan-disbursement-cron}") // run midnight
    // every day
    // TODO: the EOD service need a specific user to run it
    public void runEODService(RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {
        log.info("EodActivitiesService | STARTED");

        updateLoanRepaymentStatus();
        processScheduledDisbursement(httpServletRequest);
        processDisbursedLoans(httpServletRequest);

        log.info("EodActivitiesService | LOAN SCHEDULED PAYMENT STATUS UPDATED ");
    }

    private void updateLoanRepaymentStatus() {
        loanRepaymentScheduleRepository
                .findAllByPaymentStatusAndDueDateBefore(LoanRepaymentStatus.NOT_DUE, LocalDateTime.now())
                .forEach(schedule -> {
                    if (schedule.getGracePeriod() != null && schedule.getGracePeriod().isAfter(LocalDateTime.now())) {
                        schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
                        log.info("EodActivitiesService | SCHEDULE SET TO LATE | LOAN ID [" + schedule.getLoanId() + "]"
                                + " | SCHEDULE ID [" + schedule.getId() + "]");
                    } else {
                        schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
                        log.info("EodActivitiesService | SCHEDULE SET TO DUE | LOAN ID [" + schedule.getLoanId() + "]"
                                + " | SCHEDULE ID [" + schedule.getId() + "]");
                    }
                    loanRepaymentScheduleRepository.save(schedule);
                });
    }

    private void processScheduledDisbursement(HttpServletRequest httpServletRequest) {
        loanRepository
                .findAllByStatusAndDisburseMethod(LoanStatus.APPROVED, DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)
                .stream().filter(loan -> loan.getDisburseDate().compareTo(Timestamp.valueOf(LocalDateTime.now())) <= 0)
                .forEach(loan -> {
                    log.info("Processing Loan disbursement for Loan ID [" + loan.getLoanId() + "]");

                    try {
                        loanDisbursementService.disburseLoanToCustomer(loan,
                                httpServletRequest.getHeaders("accessToken").nextElement());
                    } catch (Exception e) {
                        log.error("EodActivitiesService | Error calculating interest for loan ID [" + loan.getLoanId() + "]",
                                e);
                        return;
                    }

                });
    }

    private void processDisbursedLoans(HttpServletRequest httpServletRequest) {
        loanRepository.findAllByStatus(LoanStatus.DISBURSED).forEach(loan -> {

            Optional<EODRecordModel> eodRecordOptional = eodRecordRepository.findByLoanIdAndRunDateAndStatus(
                    loan.getLoanId(), LocalDateTime.now().toLocalDate(), "SUCCESS");

            if (eodRecordOptional.isPresent()) {
                log.info("EodActivitiesService | skipped : {} | EOD already run for today", loan.getLoanId());
                return;
            }

            if (loan.getInterestAccrualOption() != InterestAccrualOptionEnum.ON_REQUEST_APPROVAL) {
                try {
                    calculateInterestAccured(loan, httpServletRequest);
                } catch (Exception e) {
                    log.error("EodActivitiesService | Error calculating interest for loan ID [" + loan.getLoanId() + "]",
                            e);
                    return;
                }
            }

            processRepayment(loan, httpServletRequest);
        });
    }

    private void processRepayment(LoanModel loan, HttpServletRequest httpServletRequest) {
        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanIdAndDueDateBefore(loan.getLoanId(), LocalDateTime.now());
        loanRepaymentSchedule.forEach(schedule -> {
            if (schedule.getPaymentStatus() == LoanRepaymentStatus.PAID) {
                return;
            } else {
                ResponseEntity<AccountResponseDto> accountdetails = accountRetrieverClient
                        .fetchAccountDetails(loan.getRepaymentAcct());

                if (accountdetails.getBody().getTotalBalance() == null) {
                    log.info("EodActivitiesService | skipped : {} | Insufficient balance in customer account",
                            loan.getLoanId());

                    EODRecordModel eodRecord = new EODRecordModel();
                    eodRecord.setLoanId(loan.getLoanId());
                    eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                    eodRecord.setCreatedAt(LocalDateTime.now());
                    eodRecord.setStatus("FAILED");
                    eodRecord.setMessage("Insufficient balance in customer account");
                    eodRecord.setDataDump(accountdetails.toString());
                    eodRecord.setApprovedBy("SYSTEM");
                    eodRecord.setApprovedById(null);

                    eodRecordRepository.save(eodRecord);

                    return;
                } else {
                    if (accountdetails.getBody().getTotalBalance() < schedule.getTotalAmount()) {
                        Double amountPayable = accountdetails.getBody().getTotalBalance()
                                - accountdetails.getBody().getValue().getMinBalance();
                        if (amountPayable < 1) {
                            log.info("EodActivitiesService | skipped : {} | Insufficient balance in customer account",
                                    loan.getLoanId());

                            EODRecordModel eodRecord = new EODRecordModel();
                            eodRecord.setLoanId(loan.getLoanId());
                            eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                            eodRecord.setCreatedAt(LocalDateTime.now());
                            eodRecord.setStatus("FAILED");
                            eodRecord.setMessage("Insufficient balance in customer account");
                            eodRecord.setDataDump(accountdetails.toString());
                            eodRecord.setApprovedBy("SYSTEM");
                            eodRecord.setApprovedById(null);

                            eodRecordRepository.save(eodRecord);
                            return;
                        } else {
                            if (schedule.getInterest() > amountPayable) {
                                try {
                                    postInterestPaymentJournal(loan, amountPayable, httpServletRequest);

                                    schedule.setTotalAmountPaid(amountPayable);
                                    schedule.setInterestPaid(amountPayable);
                                    schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
                                    loanRepaymentScheduleRepository.save(schedule);
                                } catch (Exception e) {
                                    log.error("EodActivitiesService | Error paying interest for loan ID ["
                                            + loan.getLoanId() + "]", e);

                                    EODRecordModel eodRecord = new EODRecordModel();
                                    eodRecord.setLoanId(loan.getLoanId());
                                    eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                                    eodRecord.setCreatedAt(LocalDateTime.now());
                                    eodRecord.setStatus("FAILED");
                                    eodRecord.setMessage(e.getMessage());
                                    eodRecord.setDataDump(e.toString());
                                    eodRecord.setApprovedBy("SYSTEM");
                                    eodRecord.setApprovedById(null);

                                    eodRecordRepository.save(eodRecord);
                                    return;
                                }
                            } else {
                                amountPayable = amountPayable - schedule.getInterest();

                                try {
                                    postInterestPaymentJournal(loan, schedule.getInterest(), httpServletRequest);
                                            postPrincialPaymentJournal(loan, amountPayable, httpServletRequest);

                                            schedule.setTotalAmountPaid(schedule.getInterest());
                                            schedule.setInterestPaid(schedule.getInterest());
                                            schedule.setPrincipalPaid(amountPayable);
                                            schedule.setPaymentStatus(LoanRepaymentStatus.PARTIALLY_PAID);
                                            loanRepaymentScheduleRepository.save(schedule);

                                        } catch (Exception e) {
                                            log.error(
                                                    "EodActivitiesService | Error paying interest and principal for loan ID ["
                                                            + loan.getLoanId() + "]",
                                                    e);

                                                    
                                                    EODRecordModel eodRecord = new EODRecordModel();
                                                    eodRecord.setLoanId(loan.getLoanId());
                                                    eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                                                    eodRecord.setCreatedAt(LocalDateTime.now());
                                                    eodRecord.setStatus("FAILED");
                                                    eodRecord.setMessage(e.getMessage());
                                                    eodRecord.setDataDump(e.toString());
                                                    eodRecord.setApprovedBy("SYSTEM");
                                                    eodRecord.setApprovedById(null);
                                        
                                                    eodRecordRepository.save(eodRecord);
                                            return;
                                        }
                                    }
                                }
                            } else {

                                try {
                                    postInterestPaymentJournal(loan, schedule.getInterest(), httpServletRequest);
                                    postPrincialPaymentJournal(loan, schedule.getPrincipal(), httpServletRequest);

                                    schedule.setTotalAmountPaid(schedule.getTotalAmountPaid());
                                    schedule.setInterestPaid(schedule.getInterest());
                                    schedule.setPrincipalPaid(schedule.getPrincipal());
                                    schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
                                    loanRepaymentScheduleRepository.save(schedule);
                                } catch (Exception e) {
                                    log.error("EodActivitiesService | Error paying interest and principal for loan ID ["
                                            + loan.getLoanId() + "]", e);

                                            
                                            EODRecordModel eodRecord = new EODRecordModel();
                                            eodRecord.setLoanId(loan.getLoanId());
                                            eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                                            eodRecord.setCreatedAt(LocalDateTime.now());
                                            eodRecord.setStatus("FAILED");
                                            eodRecord.setMessage(e.getMessage());
                                            eodRecord.setDataDump(e.toString());
                                            eodRecord.setApprovedBy("SYSTEM");
                                            eodRecord.setApprovedById(null);
                                
                                            eodRecordRepository.save(eodRecord);
                                    return;
                                }
                            }

                        }

                }

            });

            // ********** end process repayment ************/

            EODRecordModel eodRecord = new EODRecordModel();
            eodRecord.setLoanId(loan.getLoanId());
            eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
            eodRecord.setCreatedAt(LocalDateTime.now());
            eodRecord.setStatus("SUCCESS");
            eodRecord.setMessage("EOD run successfully");
            eodRecord.setApprovedBy("SYSTEM");
            eodRecord.setApprovedById(null);

            eodRecordRepository.save(eodRecord);

    }

    private void postInterestPaymentJournal(LoanModel loan, Double amountPaid, HttpServletRequest httpServletRequest) {

        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    httpServletRequest.getHeaders("accessToken").nextElement());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.InterestRepayment);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.get().getDebitLedger().getAccountNumber())
                    .debitNarration("Interest Payment")
                    .debitAmount(amountPaid)
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                    .creditNarration("Interest Payment")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getApprover())
                    .approvedBy(loan.getApprover())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getApproverBranch())
                    .approvedByBranchCode(loan.getApproverBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            String response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("EodActivitiesService | Interest payment journal posted | ", response);
        } catch (Exception e) {
            log.error("Error fetching product details", e);
        }

    }

    private void postPrincialPaymentJournal(LoanModel loan, Double amountPaid, HttpServletRequest httpServletRequest) {
        try {
            // get loan product accounting entry details
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                    httpServletRequest.getHeaders("accessToken").nextElement());
            Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                    productResponseDto.getResponseData().getAccountingEntry(),
                    AccountEventEnum.PrincipalRepayment);

            DebitEntries debitEntries = DebitEntries.builder()
                    .debitAccountNumber(accountingEntry.get().getDebitLedger().getAccountNumber())
                    .debitNarration("Principal Payment")
                    .debitAmount(amountPaid)
                    .build();

            CreditEntries creditEntries = CreditEntries.builder()
                    .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                    .creditNarration("Principal Payment")
                    .creditAmount(amountPaid)
                    .build();

            CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(loan.getApprover())
                    .approvedBy(loan.getApprover())
                    .transactionCategory(TRANSACTION_CATEGORY)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getApproverBranch())
                    .approvedByBranchCode(loan.getApproverBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStamp())
                    .initiatedDate(getUTCDateTimeStamp())
                    .valueDate(getUTCDateTimeStamp())
                    .creditEntries(List.of(creditEntries))
                    .debitEntries(List.of(debitEntries))
                    .build();

            String response = loanDisbursementService.postJournalEntry(customerJournalDto);
            log.info("EodActivitiesService | Interest principal payment journal posted | ", response);
        } catch (Exception e) {
            log.error("Error fetching product details", e);
        }

    }

    public void interestAccrualOnDisbursment(LoanModel loan, HttpServletRequest httpServletRequest) {

        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanId(loan.getLoanId());
        loanRepaymentSchedule.forEach(schedule -> {
            schedule.setInterestAccrued(schedule.getInterest());
            loanRepaymentScheduleRepository.save(schedule);

            try {
                // get loan product accounting entry details
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId(),
                        httpServletRequest.getHeaders("accessToken").nextElement());

                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                        productResponseDto.getResponseData().getAccountingEntry(),
                        AccountEventEnum.InterestAccrual);

                CreditEntries creditEntries = CreditEntries.builder()
                        .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                        .creditNarration("Interest Accrued")
                        .creditAmount(schedule.getInterest())
                        .build();

                DebitEntries debitEntries = DebitEntries.builder()
                        .debitAccountNumber(accountingEntry.get().getDebitLedger().getAccountNumber())
                        .debitNarration("Interest Accrued")
                        .debitAmount(schedule.getInterestAccrued())
                        .build();

                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                        .requestId(UUID.randomUUID().toString())
                        .initiatedBy(loan.getApprover())
                        .approvedBy(loan.getApprover())
                        .transactionCategory(TRANSACTION_CATEGORY)
                        .transactionSource(TRANSACTION_SOURCE)
                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                        .initiatedByBranchCode(loan.getApproverBranch())
                        .approvedByBranchCode(loan.getApproverBranch())
                        .thirdPartySource(SYSTEM_NAME)
                        .currencyCode(loan.getCurrency())
                        .approvedDate(getUTCDateTimeStamp())
                        .initiatedDate(getUTCDateTimeStamp())
                        .valueDate(getUTCDateTimeStamp())
                        .creditEntries(List.of(creditEntries))
                        .debitEntries(List.of(debitEntries))
                        .build();

                // Post Journal accrued to customer account
                String response = loanDisbursementService.postJournalEntry(customerJournalDto);
                log.info("EodActivitiesService | Interest accured on disbusment journal posted | ", response);
            } catch (Exception e) {
                log.error("Error fetching product details", e);
                return;
            }
        });
    }

    public void calculateInterestAccured(LoanModel loan, HttpServletRequest httpServletRequest) {
        // calculate interest accured for the day

        log.info("EodActivitiesService | calculating Interest accured for loan | Loan ID: {}", loan.getLoanId());
        EffectiveLoanDetailsDto effiectiveRates = LoanRepaymentScheduleService.getEffectiveLoanDetails(loan);

        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
            .findByLoanId(loan.getLoanId());
        loanRepaymentSchedule.forEach(schedule -> {
            Double interestAccrued = schedule.getInterestAccrued();
            // calculate interest accrued for the day
            if (schedule.getPaymentStatus() == LoanRepaymentStatus.PAID) {
                return;
            } else {
                if (interestAccrued.equals(schedule.getInterest())) {
                    return;
                } else {
                    schedule.setInterestAccrued(
                            interestAccrued + (effiectiveRates.getRate() * schedule.getPrincipal()));
                    loanRepaymentScheduleRepository.save(schedule);
                    log.info("EodActivitiesService | calculated Interest accured for loan | Loan ID: {} | Interest [{}]", loan.getLoanId(), (effiectiveRates.getRate() * schedule.getPrincipal()));

                    try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(
                                loan.getProductId(),
                                httpServletRequest.getHeaders("accessToken").nextElement());

                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                productResponseDto.getResponseData().getAccountingEntry(),
                                AccountEventEnum.InterestAccrual);

                        CreditEntries creditEntries = CreditEntries.builder()
                                .creditAccountNumber(accountingEntry.get().getCreditLedger().getAccountNumber())
                                .creditNarration("Interest Accrued")
                                .creditAmount(schedule.getInterestAccrued())
                                .build();

                        DebitEntries debitEntries = DebitEntries.builder()
                                .debitAccountNumber(accountingEntry.get().getDebitLedger().getAccountNumber())
                                .debitNarration("Interest Accrued")
                                .debitAmount(schedule.getInterestAccrued())
                                .build();

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                .requestId(UUID.randomUUID().toString())
                                .initiatedBy(loan.getApprover())
                                .approvedBy(loan.getApprover())
                                .transactionCategory(TRANSACTION_CATEGORY)
                                .transactionSource(TRANSACTION_SOURCE)
                                .transactionSubSource(TRANSACTION_SUBSOURCE)
                                .initiatedByBranchCode(loan.getApproverBranch())
                                .approvedByBranchCode(loan.getApproverBranch())
                                .thirdPartySource(SYSTEM_NAME)
                                .currencyCode(loan.getCurrency())
                                .approvedDate(getUTCDateTimeStamp())
                                .initiatedDate(getUTCDateTimeStamp())
                                .valueDate(getUTCDateTimeStamp())
                                .creditEntries(List.of(creditEntries))
                                .debitEntries(List.of(debitEntries))
                                .build();

                        // Post Journal accrued to customer account
                        String response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("EodActivitiesService | Interest accured journal posted | {}", response);
                        
                    } catch (Exception e) {
                        log.error("Error fetching product details", e);
                        return;
                    }

                }
            }
        });

    }

}

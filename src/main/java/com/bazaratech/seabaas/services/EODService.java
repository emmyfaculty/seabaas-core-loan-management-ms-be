package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.AuditMetaInfoDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
@RequiredArgsConstructor
public class EODService {
        private final LoanRepository loanRepository;
        private final Logger log = LoggerFactory.getLogger(this.getClass());
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final LoanDisbursementService loanDisbursementService;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final AccountRetrieverClient accountRetrieverClient;
        private final SystemsAuditUtil systemsAuditUtil;
        private final AuditLogPublisherService auditLogPublisherService;
        private final LoanRequestRepository loanRequestRepository;
        private final PerfomanceConfigurationRepository performanceConfigurationRepository;
        private final OverdraftContractRepository overdraftContractRepository;
        private final EODInterestAccrualService eodInterestAccrualService;
        private final EODLoanRepaymentService eodLoanRepaymentService;
        private final EODOverdraftService eodOverdraftService;
        private final EODAccrualRecordRepository eodAccrualRecordRepository;

        private final LoanTranchRepository loanTranchRepository;

        private JournalResponseStatus journalResponseStatus;
        Map<String, String> changedFields = new HashMap<>();

        @Autowired
        @Qualifier("alternateAsyncExecutor")
        private AsyncTaskExecutor alternateAsyncExecutor;


        @Async
        public void runEODService(HttpServletRequest httpServletRequest,
                                  Map<String, String> loanMap, List<EODRunTriggerDto> eodRequestDto) {
                LocalDateTime startTime = LocalDateTime.now();
                log.info("EodActivitiesService | STARTED");

                try {

                        Map<UUID, ProductResponseDto> inMemoryProductCache = new HashMap<>();

                        EODRunTriggerDto eodRunTriggerLoanRepayment = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanAccrual = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_CUSTOMER_LOAN_ACCRUALS))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftAccrual = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_ACCRUALS))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerOverdraftCapitalization = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_OVERDRAFT_CAPITALIZATION))
                                .findFirst().orElse(null);

                        EODRunTriggerDto eodRunTriggerLoanRepaymentReminders = eodRequestDto.stream()
                                .filter(eodTrigger ->
                                        eodTrigger.getActivityName().equalsIgnoreCase(EOD_LOAN_REPAYMENTS_REMINDERS))
                                .findFirst().orElse(null);

                        //Return disbursed loans
                        List<LoanModel> disbursedLoans = eodRunTriggerLoanAccrual != null ? loanRepository.findAllByStatus(LoanStatus.DISBURSED) : null;

                        List<OverdraftContractModel> activeOverdraftContracts = eodRunTriggerOverdraftCapitalization != null || eodRunTriggerOverdraftAccrual != null ?
                                overdraftContractRepository.findAllByStatus(OverdraftContractStatus.ACTIVE) : null;

                        if(eodRunTriggerLoanRepayment != null || eodRunTriggerLoanAccrual != null) {
                                updateLoanRepaymentStatus(eodRequestDto.get(0).getCoreBankingDate(), inMemoryProductCache);
                        }

                        final List<LoanRepaymentScheduleModel> loansDueForRepayment = eodRunTriggerLoanRepayment != null ?
                                loanRepaymentScheduleRepository.findAllUnpaidSchedules() : null;

                        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

                        processScheduledDisbursement(loanMap, httpServletRequest, auditMetaInfoDto);

                        // run loan performance classification for all loans after all processes
                        if(disbursedLoans!=null){
                                disbursedLoans.forEach(loan -> loanPerformance(loan, eodRequestDto.get(0).getCoreBankingDate()));
                        }

                        CompletableFuture<Void> loanInterestAccrual = null;
                        CompletableFuture<Void> overdraftInterestAccrual = null;


                        if (eodRunTriggerLoanAccrual != null) {
                                loanInterestAccrual = CompletableFuture.runAsync(() -> {
                                        eodInterestAccrualService.processInterestAccrualForDisbursedLoans(disbursedLoans, eodRunTriggerLoanAccrual, inMemoryProductCache);
                                }, alternateAsyncExecutor)
                                .exceptionally(ex -> {return null; });
                        }

                        if (eodRunTriggerOverdraftAccrual != null) {
                                overdraftInterestAccrual = CompletableFuture.runAsync(() -> {
                                        eodOverdraftService.overdraftEODAccrualActivities(activeOverdraftContracts, eodRunTriggerOverdraftAccrual);
                                }, alternateAsyncExecutor)
                                .exceptionally(ex -> {return null; });

                        }

                        if(eodRunTriggerLoanRepayment != null) {
                                if(loanInterestAccrual != null) {
                                        loanInterestAccrual.join();
                                }
                                eodLoanRepaymentService.processEODForDueRepayments(loansDueForRepayment, eodRunTriggerLoanRepayment, inMemoryProductCache);
                        }

                        if (eodRunTriggerOverdraftCapitalization != null) {
                                if(overdraftInterestAccrual != null) {
                                        overdraftInterestAccrual.join();
                                }
                                eodOverdraftService.overdraftEODCapitalizationActivities(activeOverdraftContracts, eodRunTriggerOverdraftAccrual);
                        }

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                                        "",
                                        "", startTime, "run-eod-service", changedFields.toString(),
                                        auditMetaInfoDto.getDebitAccountLedgers(),
                                        auditMetaInfoDto.getCreditAccountLedgers(),
                                        auditMetaInfoDto.getLoanEntryInformation(),
                                        auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProductName(), null,
                                        null, httpServletRequest);

                } catch (Exception ex) {
                        log.error("Error executing EodService | runEODService | {}",
                                        CommonUtil.getStackTraceAsString(ex, 4));
                }

        }

        private void updateLoanRepaymentStatus(LocalDate coreBankingDate, Map<UUID, ProductResponseDto> inMemoryProductCache) {

                List<LoanRepaymentScheduleModel> unpaidLoanSchedules = loanRepaymentScheduleRepository.findAllUnpaidSchedulesIncludeNotDue();

                Map<UUID, List<LoanRepaymentScheduleModel>> groupedRepaymentSchedulesByLoanId = unpaidLoanSchedules
                        .stream()
                        .collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId));

                for (Map.Entry<UUID, List<LoanRepaymentScheduleModel>> entry : groupedRepaymentSchedulesByLoanId.entrySet()) {
                        try {
                                UUID loanId = entry.getKey();

                                List<LoanRepaymentScheduleModel> loanRepaymentSchedules = entry.getValue();

                                if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream().anyMatch(schedule -> schedule.getScheduleStartDate() == null )) {
                                        updateLoanScheduleStartDates(loanId, loanRepaymentSchedules);
                                }
                        } catch(Exception ex) {
                                log.error("EodService | Error updating loan schedule start date | repayment schedule | {} | {}",
                                        groupedRepaymentSchedulesByLoanId, CommonUtil.getStackTraceAsString(ex, 4));
                        }
                }
                //Refresh to get updated schedules
                unpaidLoanSchedules = loanRepaymentScheduleRepository.findAllUnpaidSchedulesIncludeNotDue();

                unpaidLoanSchedules
                                .forEach(schedule -> {

                                        try {
                                                if ((schedule.getPrincipal().add(schedule.getInterest()))
                                                                .compareTo(BigDecimal.ZERO) == 0) {

                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
                                                        loanRepaymentScheduleRepository.save(schedule);

                                                        log.info("EodActivitiesService | SCHEDULE SET TO PAID FOR BULLET LOAN | LOAN ID ["
                                                                + schedule.getLoanId()
                                                                + "]"
                                                                + " | SCHEDULE ID [" + schedule.getId() + "]");

                                                } else {

                                                        if ((schedule.getDueDate().isBefore(coreBankingDate) || schedule.getDueDate().equals(coreBankingDate))
                                                                        && schedule.getGracePeriod().isAfter(coreBankingDate)) {

                                                                schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
                                                                loanRepaymentScheduleRepository.save(schedule);


                                                                log.info("EodActivitiesService | SCHEDULE SET TO DUE | LOAN ID ["
                                                                        + schedule.getLoanId()
                                                                        + "]"
                                                                        + " | SCHEDULE ID [" + schedule.getId() + "]");

                                                        } else if (schedule.getGracePeriod().isBefore(coreBankingDate)) {

                                                                schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
                                                                loanRepaymentScheduleRepository.save(schedule);

                                                                calculatePenalties(schedule, inMemoryProductCache);




                                                                log.info("EodActivitiesService | SCHEDULE SET TO LATE | LOAN ID ["
                                                                        + schedule.getLoanId()
                                                                        + "]"
                                                                        + " | SCHEDULE ID [" + schedule.getId() + "]");
                                                        }

                                                }
                                        } catch(Exception ex) {
                                                log.error("EodService | Error updating loan schedule status EodService | repayment schedule | {} | {}",
                                                        schedule.getId(), CommonUtil.getStackTraceAsString(ex, 4));
                                        }

                                });

        }

        private void calculatePenalties(LoanRepaymentScheduleModel schedule, Map<UUID, ProductResponseDto> inMemoryProductCache) {

                Optional<LoanModel> loanModelOptional = loanRepository.findById(schedule.getLoanId());
                LoanModel loan = null;
                if (!loanModelOptional.isPresent()) {
                        throw new NotFoundException(String.format("EodActivitiesService | processPenalties | Loan Id %s not found",
                                                        schedule.getLoanId()));
                }
                loan = loanModelOptional.get();

                ProductResponseDto productResponseDto = null;

                if(inMemoryProductCache.containsKey(loan.getProductId())) {
                        productResponseDto = inMemoryProductCache.get(loan.getProductId());
                } else {
                        productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

                        inMemoryProductCache.put(loan.getProductId(), productResponseDto);
                }

                String accessToken = CommonUtil.getCurrentUserToken();

                // get account details for the repayment account
                ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                                .fetchAccountDetails(loan.getRepaymentAcct(),
                                                CommonUtil.prependBearerToAccessToken(accessToken));

                if (accountdetails.getBody().getValue() == null) {
                        throw new NotFoundException("Account not found");
                }



                UUID accountUUID = accountdetails.getBody().getValue().getAccountUUID();

                //taking out the PND for now

                // try {
                //         // set account to post no debit
                //         AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
                //         accountUpdateRequestDto.setAccountUuid(accountUUID.toString());
                //         accountUpdateRequestDto.setPnd(true);

                //         log.info("EodActivitiesService | Set account to POD: {}",
                //                         objectMapper.writeValueAsString(accountUpdateRequestDto));
                //         ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
                //                         .updateAccount(accountUpdateRequestDto, accessToken);

                // } catch (Exception e) {
                //         log.error("EodActivitiesService | Error setting account to POD: {}", e.getMessage());
                // }

                if (productResponseDto.getResponseData().isHasPenalty()) {
                        log.info("EodActivitiesService | CALCULATING LATE PENALTIES | LOAN ID [" + schedule.getLoanId()
                                        + "]"
                                        + " | SCHEDULE ID [" + schedule.getId() + "]");

                        // calculate penalty
                        // get number days between grace period and now
                        // TODO: Penalty calculation (i.e. grace period) should be based on loan product configuration, this has been hardcoded for now till implementation is done on Credit factory
                        
                        EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository
                                        .findLastSuccessfulEODAccrual(loan.getLoanId())
                                        .stream().findFirst().orElse(null);

                        LocalDate accrualStartDate = accrualRecordModel != null ? accrualRecordModel.getAccrualDate() :
                                                        loan.getLastEodDate() != null ? loan.getLastEodDate()
                                                        : loan.getDisburseDate().toLocalDateTime().toLocalDate();

                        BigDecimal daysPastDue = BigDecimal.valueOf(
                                        ChronoUnit.DAYS.between(schedule.getGracePeriod() != null ? schedule.getGracePeriod() : schedule.getDueDate(), accrualStartDate));
                        


                        BigDecimal oldPenalty = schedule.getPenalty() != null ? schedule.getPenalty() : BigDecimal.ZERO;

                        //Turn off penalty accrual for now
                        if(productResponseDto.getResponseData().isHasPenalty() && false) {
                                BigDecimal penalty = BigDecimal.valueOf(productResponseDto.getResponseData()
                                                .getChargeAndTaxResponse().getInterestRate()
                                                / 100)
                                        .multiply(schedule.getPrincipal().subtract(schedule.getPrincipalPaid()))
                                        .multiply(daysPastDue);
                                schedule.setPenalty(penalty.add(oldPenalty));
                                loanRepaymentScheduleRepository.save(schedule);

                                Optional<AccountingEntryDto> accountingEntry = CommonUtil
                                        .findAccountingEntryByEventName(
                                                productResponseDto.getResponseData()
                                                        .getAccountingEntry(),
                                                AccountEventEnum.PenaltyAccrual);
                                if(penalty.compareTo(BigDecimal.ZERO) > 0) {
                                        postPenaltyAccrualJournal(loan, penalty, accessToken, accountingEntry.get());
                                }
                        }
                }

        }

        private void processScheduledDisbursement(Map<String, String> loanMap,
                        HttpServletRequest httpServletRequest, AuditMetaInfoDto auditMetaInfoDto) {
                loanRequestRepository
                                .findAllByStatusInAndLoanTypeNameIn(Arrays.asList(LoanStatus.APPROVED),
                                                Arrays.asList(LoanTypesEnum.CORPORATE.name(),
                                                                LoanTypesEnum.INDIVIDUAL.name()))
                                .stream()
                                .filter(CommonUtil::hasAnyDueDisbursement)
                                .forEach(loanRequest -> {
                                        log.info("Processing Loan disbursement for Loan Request ID ["
                                                        + loanRequest.getRequestId() + "]");
                                        try {
                                                Collection<LoanTranchModel> loanDisbursements = loanTranchRepository
                                                                .findAllByRequestId(loanRequest.getRequestId());
                                                loanDisbursementService.disburseLoanToCustomer(loanRequest,
                                                                loanDisbursements, loanMap,
                                                                auditMetaInfoDto);
                                        } catch (Exception e) {
                                                log.error(
                                                                "EodActivitiesService | Error disbursing loan for Loan Request ID ["
                                                                                + loanRequest.getLoanId() + "]",
                                                                e);
                                                return;
                                        }
                                });
        }

        ///////////////////////////////////////////////////////////////////////////////////////////////////

        private void postPenaltyAccrualJournal(LoanModel loan, BigDecimal penalty, String accessToken,
                        AccountingEntryDto accountingEntry) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {

                        accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("DEBIT")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration("Penalty Accrual - Loan "
                                                                        + loan.getProductName() + " - Loan Ref "
                                                                        + loan.getLoanAccount())
                                                        .debitAmount(roundBigDecimalAmount(penalty))
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Penalty Accrual - Loan "
                                                                        + loan.getProductName() + " - Loan Ref "
                                                                        + loan.getLoanAccount())
                                                        .creditAmount(roundBigDecimalAmount(penalty))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(SYSTEM_NAME)
                                        .approvedBy(SYSTEM_NAME)
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .loanContractId(loan.getLoanId().toString())
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .transactionSubSource(TRANSACTION_SUBSOURCE)
                                        .initiatedByBranchCode(loan.getInitiatorBranch())
                                        .approvedByBranchCode(loan.getReviewerBranch())
                                        .thirdPartySource(SYSTEM_NAME)
                                        .currencyCode(loan.getCurrency())
                                        .approvedDate(getUTCDateTimeStamp())
                                        .initiatedDate(getUTCDateTimeStamp())
                                        .valueDate(getUTCDateTimeStamp())
                                        .loanContractId(loan.getLoanAccount())
                                        .isFuture(false)
                                        .isCrossCurrency(false)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService
                                        .postJournalEntry(transactionJournalDto);
                        log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);

                        throw e;
                }
        }

        public void interestAccrualOnDisbursment(LoanModel loan, String accessToken) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                                .findByLoanId(loan.getLoanId());
                loanRepaymentSchedule.forEach(schedule -> {
                        schedule.setInterestAccrued(schedule.getInterest());
                        loanRepaymentScheduleRepository.save(schedule);

                        try {
                                ProductResponseDto productResponseDto = productDetails
                                                .retrieveProductDetails(loan.getProductId());
                                Optional<AccountingEntryDto> accountingEntry = CommonUtil
                                                .findAccountingEntryByEventName(
                                                                productResponseDto.getResponseData()
                                                                                .getAccountingEntry(),
                                                                AccountEventEnum.InterestAccrual);

                                accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                        if (ledger.getType().equalsIgnoreCase("Debit")) {
                                                DebitEntries debitEntry = DebitEntries.builder()
                                                                .debitAccountNumber(ledger.getAccountNumber())
                                                                .debitNarration("Interest Accrual - Loan "
                                                                                + loan.getProductName() + " - Loan Ref "
                                                                                + loan.getLoanAccount())
                                                                .debitAmount(schedule.getInterestAccrued())
                                                                .build();

                                                debitEntries.add(debitEntry);
                                        } else {
                                                CreditEntries creditEntry = CreditEntries.builder()
                                                                .creditAccountNumber(ledger.getAccountNumber())
                                                                .creditNarration("Interest Accrual - Loan "
                                                                                + loan.getProductName() + " - Loan Ref "
                                                                                + loan.getLoanAccount())
                                                                .creditAmount(roundBigDecimalAmount(
                                                                                schedule.getInterest()))
                                                                .build();

                                                creditEntries.add(creditEntry);
                                        }

                                });

                                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
                                                .requestId(UUID.randomUUID().toString())
                                                .initiatedBy(loan.getCreatedBy())
                                                .approvedBy(loan.getReviewedBy())
                                                .transactionCategory(TRANSACTION_CATEGORY)
                                                .loanContractId(loan.getLoanId().toString())
                                                .transactionSource(TRANSACTION_SOURCE)
                                                .transactionSubSource(TRANSACTION_SUBSOURCE)
                                                .initiatedByBranchCode(loan.getInitiatorBranch())
                                                .approvedByBranchCode(loan.getReviewerBranch())
                                                .thirdPartySource(SYSTEM_NAME)
                                                .currencyCode(loan.getCurrency())
                                                .approvedDate(getUTCDateTimeStamp())
                                                .initiatedDate(getUTCDateTimeStamp())
                                                .valueDate(getUTCDateTimeStamp())
                                                .loanContractId(loan.getLoanAccount())
                                                .isFuture(false)
                                                .isCrossCurrency(false)
                                                .creditEntries(creditEntries)
                                                .debitEntries(debitEntries)
                                                .build();

                                // Post Journal accrued to customer account
                                journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
                                log.info("EodActivitiesService | Interest accured on disbusment journal posted | ",
                                                journalResponseStatus.getJournal_response_body());
                        } catch (Exception e) {
                                log.error("Error processing payment", e);
                                return;
                        }
                });
        }

        private void loanPerformance(LoanModel loan, LocalDate coreBankingDate) {

                LoanRepaymentScheduleModel oldestLoanSchedule = loanRepaymentScheduleRepository
                                .findOldestUnpaidSchedule(loan.getLoanId());

                // What if oldest schdule does not exist?
                if (oldestLoanSchedule != null) {

                        int dpd = 0;

                        LocalDate performanceClassificationDate = oldestLoanSchedule.getGracePeriod() != null
                                        ? oldestLoanSchedule.getGracePeriod()
                                        : oldestLoanSchedule.getDueDate();

                        if (performanceClassificationDate.isBefore(coreBankingDate)) {
                                dpd = (int) ChronoUnit.DAYS.between(performanceClassificationDate, coreBankingDate);
                        }

                        PerformanceConfigurationModel performanceConfiguration = performanceConfigurationRepository
                                        .findWhereStartDpdIsGreaterThanEqualAndEndDpdIsLessThanEqual(dpd, dpd);

                        log.info("EodActivitiesService | Loan Performance | Loan ID: {} | DPD: {} | Performance Category: {}",
                                        loan.getLoanId(), dpd, performanceConfiguration);

                        if (performanceConfiguration != null) {
                                loan.setPerformanceCategoryId(performanceConfiguration.getLm_id());
                                loan.setPerformanceCategoryName(performanceConfiguration.getLm_name());
                                loanRepository.save(loan);
                        }
                }

        }

        public void updateLoanScheduleStartDates(UUID loanId, List<LoanRepaymentScheduleModel> loanRepaymentSchedules) {

                try {
                        int index = 0;

                        LoanModel loanDetail = loanRepository.findById(loanId).get();

                        for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedules) {
                                if (index == 0) {
                                        if (loanDetail.getDisburseDate() != null) {
                                                schedule.setScheduleStartDate(loanDetail.getDisburseDate().toLocalDateTime().toLocalDate());
                                        } else {
                                                int daysCount = 0;
                                                if (loanDetail.getRepaymentFrequency().equals(LoanRepaymentFrequency.CUSTOM)) {
                                                        daysCount =  loanDetail.getCustomTenor() * CommonUtil.getCustomPeriodInDays(loanDetail.getCustomTenorDuration());
                                                } else {
                                                        daysCount = CommonUtil.getLoanTenorInDays(loanDetail.getTenorPeriod());
                                                }
                                                schedule.setScheduleStartDate(schedule.getDueDate().minusDays(daysCount));
                                        }
                                        loanRepaymentScheduleRepository.save(schedule);
                                } else {
                                        schedule.setScheduleStartDate(loanRepaymentSchedules.get(index - 1).getDueDate());
                                        loanRepaymentScheduleRepository.save(schedule);
                                }
                                index++;
                        }
                } catch (Exception e) {
                        log.error("Error updating loan schedule start date", e);
                }
                
        }
}

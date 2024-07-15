package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.management.AccountUpdateRequestDto;
import com.bazaratech.seabaas.client.account.management.AccountUpdateResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.eod.EODActivityLoggingClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.AuditMetaInfoDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.*;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.dto.response.EODResponseDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.dto.response.ProductChargeAndTaxResponseBodyDto;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.util.concurrent.MoreExecutors;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static com.bazaratech.seabaas.util.CommonUtil.*;
import static com.bazaratech.seabaas.util.Constants.*;

@Service
public class EODService {
        private final LoanRepository loanRepository;
        private final Logger log = LoggerFactory.getLogger(this.getClass());
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final LoanDisbursementService loanDisbursementService;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;
        private final SystemsAuditUtil systemsAuditUtil;
        private final AuditLogPublisherService auditLogPublisherService;
        private final ObjectMapper objectMapper;
        private final LoanRequestRepository loanRequestRepository;
        private final OverdraftService overdraftService;
        private final LoanDisbursementsRepository loanDisbursementsRepository;
        private final PerfomanceConfigurationRepository performanceConfigurationRepository;
        private final EODInterestAccuralService eodInterestAccuralService;
        private final EODLoanRepaymentService eodLoanRepaymentService;

        private JournalResponseStatus journalResponseStatus;
        Map<String, String> changedFields = new HashMap<>();

        private ThreadPoolExecutor executor;
        private ExecutorService executorService;

        public EODService(LoanRepository loanRepository,
                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                        EODAccuralRecordRepository eodRecordRepository, LoanDisbursementService loanDisbursementService,
                        final LoanRequestRepository loanRequestRepository,
                        AccountRetrieverClient accountRetrieverClient,
                        RetrieveProductCreditFactoryDetails productDetails,
                        SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService,
                        ObjectMapper objectMapper, AccountManagementClient accountManagementClient,
                        EODActivityLoggingClient eodActivityLoggingClient,
                        LoanRepaymentScheduleService loanRepaymentScheduleService,
                        OverdraftService overdraftService, LoanDisbursementsRepository loanDisbursementsRepository,
                        PerfomanceConfigurationRepository performanceConfigurationRepository,
                        EODInterestAccuralService eodInterestAccuralService,
                        EODLoanRepaymentService eodLoanRepaymentService,
                        AccuralRecordRepository accuralRecordRepository) {
                this.loanRepository = loanRepository;
                this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
                this.loanDisbursementService = loanDisbursementService;
                this.productDetails = productDetails;
                this.accountRetrieverClient = accountRetrieverClient;
                this.systemsAuditUtil = systemsAuditUtil;
                this.auditLogPublisherService = auditLogPublisherService;
                this.accountManagementClient = accountManagementClient;
                this.objectMapper = objectMapper;
                this.loanRequestRepository = loanRequestRepository;
                this.overdraftService = overdraftService;
                this.performanceConfigurationRepository = performanceConfigurationRepository;
                this.loanDisbursementsRepository = loanDisbursementsRepository;
                this.eodInterestAccuralService = eodInterestAccuralService;
                this.eodLoanRepaymentService = eodLoanRepaymentService;

                executor = (ThreadPoolExecutor) Executors.newFixedThreadPool(5);
                executorService = MoreExecutors.getExitingExecutorService(executor, 10000, TimeUnit.MILLISECONDS);

        }

        public void runEODService(HttpServletRequest httpServletRequest, String accessToken,
                        List<LoanModel> disbursedLoans,
                        UserProfileDto userProfile,
                        Map<String, String> loanMap,
                        EODRunTriggerDto eodRunTriggerDto) {
                LocalDateTime startTime = LocalDateTime.now();
                log.info("EodActivitiesService | STARTED");

                AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

                disbursedLoans.forEach(this::loanPerformance);

                updateLoanRepaymentStatus(accessToken);
                processScheduledDisbursement(accessToken, loanMap, httpServletRequest, auditMetaInfoDto);
                eodInterestAccuralService.processInterestAccrualForDisbursedLoans(accessToken, disbursedLoans,
                                eodRunTriggerDto);
                overdraftService.OverDraftEODActivites(accessToken, userProfile);

                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, accessToken, userProfile,
                                httpServletRequest, "",
                                "", startTime, "run-eod-service", changedFields.toString(),
                                auditMetaInfoDto.getDebitAccountLedgers(),
                                auditMetaInfoDto.getCreditAccountLedgers(),
                                auditMetaInfoDto.getLoanEntryInformation(),
                                auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProduct(), null,
                                null);

        }

        private void updateLoanRepaymentStatus(String accessToken) {
                loanRepaymentScheduleRepository
                                .findAllUnpaidSchedules()
                                .forEach(schedule -> {
                                        if (schedule.getGracePeriod() != null) {

                                                if (schedule.getGracePeriod().isBefore(LocalDateTime.now())) {
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
                                                        loanRepaymentScheduleRepository.save(schedule);

                                                        log.info("EodActivitiesService | SCHEDULE SET TO DUE | LOAN ID ["
                                                                        + schedule.getLoanId()
                                                                        + "]"
                                                                        + " | SCHEDULE ID [" + schedule.getId() + "]");

                                                } else if (schedule.getGracePeriod()
                                                                .isBefore(LocalDateTime.now().minusDays(1))) {
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
                                                        processPenalties(accessToken, schedule);

                                                        log.info("EodActivitiesService | SCHEDULE SET TO LATE | LOAN ID ["
                                                                        + schedule.getLoanId()
                                                                        + "]"
                                                                        + " | SCHEDULE ID [" + schedule.getId() + "]");
                                                }

                                        }
                                });

        }

        private void processPenalties(String accessToken, LoanRepaymentScheduleModel schedule) {

                Optional<LoanModel> loanModelOptional = loanRepository.findById(schedule.getLoanId());
                LoanModel loan = null;
                if (!loanModelOptional.isPresent()) {
                        throw new NotFoundException(
                                        String.format("EodActivitiesService | processPenalties | Loan Id %s not found",
                                                        schedule.getLoanId()));
                }
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

                // get account details for the repayment account
                ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                                .fetchAccountDetails(loan.getRepaymentAcct(),
                                                CommonUtil.prependBearerToAccessToken(accessToken));

                if (accountdetails.getBody().getValue() == null) {
                        throw new NotFoundException("Account not found");
                }

                UUID accountUUID = accountdetails.getBody().getValue().getAccountUUID();

                try {
                        // set account to post no debit
                        AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
                        accountUpdateRequestDto.setAccountUuid(accountUUID.toString());
                        accountUpdateRequestDto.setPnd(true);
                        log.info("EodActivitiesService | Set account to POD: {}",
                                        objectMapper.writeValueAsString(accountUpdateRequestDto));
                        ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
                                        .updateAccount(accountUpdateRequestDto, accessToken);

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error setting account to POD: {}", e.getMessage());
                }

                if (productResponseDto.getResponseData().isHasPenalty()) {
                        log.info("EodActivitiesService | CALCULATING LATE PENALTIES | LOAN ID [" + schedule.getLoanId()
                                        + "]"
                                        + " | SCHEDULE ID [" + schedule.getId() + "]");

                        // calculate penalty
                        if (schedule.getInterestAccrued() != null) {
                                BigDecimal penalty = BigDecimal.valueOf(productResponseDto.getResponseData()
                                                .getChargeAndTaxResponse().getInterestRate()
                                                / 100).multiply(schedule.getInterestAccrued());
                                schedule.setPenalty(penalty);
                                loanRepaymentScheduleRepository.save(schedule);

                                Optional<AccountingEntryDto> accountingEntry = CommonUtil
                                                .findAccountingEntryByEventName(
                                                                productResponseDto.getResponseData()
                                                                                .getAccountingEntry(),
                                                                AccountEventEnum.PenaltyAccrual);

                                postPenaltyAccuralJournal(loan, penalty, accessToken, accountingEntry.get());

                        }

                } else {
                        loanRepaymentScheduleRepository.save(schedule);
                }

        }

        private void processScheduledDisbursement(String accessToken, Map<String, String> loanMap,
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
                                                Collection<LoanDisbursementModel> loanDisbursements = loanDisbursementsRepository
                                                                .findAllByRequestId(loanRequest.getRequestId());
                                                loanDisbursementService.disburseLoanToCustomer(loanRequest,
                                                                loanDisbursements, accessToken,
                                                                loanMap,
                                                                httpServletRequest, auditMetaInfoDto);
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

        private void postPenaltyAccuralJournal(LoanModel loan, BigDecimal penalty, String accessToken,
                        AccountingEntryDto accountingEntry) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {

                        accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("DEBIT")) {
                                        DebitEntries debitEntry = DebitEntries.builder()
                                                        .debitAccountNumber(ledger.getAccountNumber())
                                                        .debitNarration("Penalty Accrual | Loan ID [" + loan.getLoanId()
                                                                        + "]")
                                                        .debitAmount(roundBigDecimalAmount(penalty))
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Penalty Accrual | Loan ID ["
                                                                        + loan.getLoanId() + "]")
                                                        .creditAmount(roundBigDecimalAmount(penalty))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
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
                                        .isCrossCurrency(true)
                                        .creditEntries(creditEntries)
                                        .debitEntries(debitEntries)
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);

                        throw e;
                }
        }

        public void interestAccrualOnDisbursment(LoanModel loan, String accessToken) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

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
                                                                .debitNarration("Interest Accrued | Loan ID ["
                                                                                + loan.getLoanId() + "]")
                                                                .debitAmount(schedule.getInterestAccrued())
                                                                .build();

                                                debitEntries.add(debitEntry);
                                        } else {
                                                CreditEntries creditEntry = CreditEntries.builder()
                                                                .creditAccountNumber(ledger.getAccountNumber())
                                                                .creditNarration("Interest Accrued | Loan ID ["
                                                                                + loan.getLoanId() + "]")
                                                                .creditAmount(roundBigDecimalAmount(
                                                                                schedule.getInterest()))
                                                                .build();

                                                creditEntries.add(creditEntry);
                                        }

                                });

                                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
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
                                                .isCrossCurrency(true)
                                                .creditEntries(creditEntries)
                                                .debitEntries(debitEntries)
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

        private void loanPerformance(LoanModel loan) {

                LoanRepaymentScheduleModel oldestLoanSchedule = loanRepaymentScheduleRepository
                                .findOldestUnpaidSchedule(loan.getLoanId());

                int dpd = (int) ChronoUnit.DAYS.between(oldestLoanSchedule.getGracePeriod(), LocalDateTime.now());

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

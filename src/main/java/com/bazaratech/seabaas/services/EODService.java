package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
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
import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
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

import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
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
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.*;

@Service
public class EODService {
        public static final String POSTED_TAX_AMOUNT = "tax";
        public static final String POSTED_CHARGE_AMOUNT = "charge";
        public static final String INTEREST_REPAYMENT = "Interest Repayment";
        public static final String PRINCIPAL_REPAYMENT = "Principal Repayment";
        private final LoanRepository loanRepository;
        private final Logger log = LoggerFactory.getLogger(this.getClass());
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final EODRecordRepository eodRecordRepository;
        private final LoanDisbursementService loanDisbursementService;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;
        private final EODActivityLoggingClient eodActivityLoggingClient;
        private final TaxDetailRetriever taxDetailRetriever;
        private final ChargeDetailRetriever chargeDetailsRetriever;
        private final SystemsAuditUtil systemsAuditUtil;
        private final AuditLogPublisherService auditLogPublisherService;
        private final ObjectMapper objectMapper;
        private final LoanRequestRepository loanRequestRepository;
        private final OverdraftService overdraftService;
        private final LoanRepaymentScheduleService loanRepaymentScheduleService;
        private final LoanDisbursementsRepository loanDisbursementsRepository;
        private final PerfomanceConfigurationRepository performanceConfigurationRepository;
        private final AccuralRecordRepository accuralRecordRepository;

        private static final String EOD_CUSTOMER_LOAN_ACCURALS = "Customer Loan Accruals";
        private static final String EOD_LOAN_REPAYMENTS = "Loan repayments";

        private static final List<String> EOD_ACTIVITY_NAMES = List.of(EOD_CUSTOMER_LOAN_ACCURALS, EOD_LOAN_REPAYMENTS);

        private String EodStatus = "";
        private String EodMessage = "";
        private String EodDumoData = "";
        private String interestAccuralStatus = "Not done";
        private String performanceClassificationStatus = "Not done";
        private String penaltyAccuralStatus = "Not done";
        private String principalRepaymentStatus = "Not done";
        private String interestRepaymentStatus = "Not done";
        private String penaltyRepaymentStatus = "Not done";
        private String chargesRepaymentStatus = "Not done";

        private JournalResponseStatus journalResponseStatus;
        Map<String, String> changedFields = new HashMap<>();

        private ThreadPoolExecutor executor;
        private ExecutorService executorService;

        public EODService(LoanRepository loanRepository,
                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                        EODRecordRepository eodRecordRepository, LoanDisbursementService loanDisbursementService,
                        final LoanRequestRepository loanRequestRepository,
                        AccountRetrieverClient accountRetrieverClient,
                        RetrieveProductCreditFactoryDetails productDetails,
                        SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService,
                        TaxDetailRetriever taxDetailRetriever, ObjectMapper objectMapper,
                        ChargeDetailRetriever chargeDetailsRetriever, AccountManagementClient accountManagementClient,
                        EODActivityLoggingClient eodActivityLoggingClient,
                        LoanRepaymentScheduleService loanRepaymentScheduleService,
                        OverdraftService overdraftService, LoanDisbursementsRepository loanDisbursementsRepository,
                        PerfomanceConfigurationRepository performanceConfigurationRepository,
                        AccuralRecordRepository accuralRecordRepository) {
                this.loanRepository = loanRepository;
                this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
                this.eodRecordRepository = eodRecordRepository;
                this.loanDisbursementService = loanDisbursementService;
                this.productDetails = productDetails;
                this.accountRetrieverClient = accountRetrieverClient;
                this.systemsAuditUtil = systemsAuditUtil;
                this.auditLogPublisherService = auditLogPublisherService;
                this.taxDetailRetriever = taxDetailRetriever;
                this.chargeDetailsRetriever = chargeDetailsRetriever;
                this.accountManagementClient = accountManagementClient;
                this.eodActivityLoggingClient = eodActivityLoggingClient;
                this.loanRepaymentScheduleService = loanRepaymentScheduleService;
                this.objectMapper = objectMapper;
                this.loanRequestRepository = loanRequestRepository;
                this.overdraftService = overdraftService;
                this.performanceConfigurationRepository = performanceConfigurationRepository;
                this.loanDisbursementsRepository = loanDisbursementsRepository;
                this.accuralRecordRepository = accuralRecordRepository;

                executor = (ThreadPoolExecutor) Executors.newFixedThreadPool(5);
                executorService = MoreExecutors.getExitingExecutorService(executor, 10000, TimeUnit.MILLISECONDS);

        }

        public ResponseEntity<EODResponseDto> runEODService(HttpServletRequest httpServletRequest, String accessToken,
                        UserProfileDto userProfile,
                        Map<String, String> loanMap,
                        EODRunTriggerDto eodRunTriggerDto) {
                LocalDateTime startTime = LocalDateTime.now();
                log.info("EodActivitiesService | STARTED");

                AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
                List<LoanModel> disbursedLoans = loanRepository.findAllByStatus(LoanStatus.DISBURSED);

                executor.execute(() -> {
                        // update loan performance - do we want to do this here or higher up
                        disbursedLoans.forEach(this::loanPerformance);

                });

                log.info("EodActivitiesService | LOANS DUE FOR ACCURAL | COUNT [{}]", disbursedLoans.size());

                executor.execute(() -> {
                        updateLoanRepaymentStatus(accessToken);
                        processScheduledDisbursement(accessToken, loanMap, httpServletRequest, auditMetaInfoDto);
                        processInterestAccrualForDisbursedLoans(accessToken, disbursedLoans, eodRunTriggerDto);

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, accessToken, userProfile,
                                        httpServletRequest, "",
                                        "", startTime, "run-eod-service", changedFields.toString(),
                                        auditMetaInfoDto.getDebitAccountLedgers(),
                                        auditMetaInfoDto.getCreditAccountLedgers(),
                                        auditMetaInfoDto.getLoanEntryInformation(),
                                        auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProduct(), null, null);

                });

                List<LoanRepaymentScheduleModel> loansDueForRepayment = loanRepaymentScheduleRepository
                                .findAllUnpaidSchedules();

                log.info("EodActivitiesService | LOANS DUE FOR REPAYMENT | COUNT [{}]", loansDueForRepayment.size());

                executor.execute(() -> {
                        processEODForDueRepayments(accessToken, loansDueForRepayment, eodRunTriggerDto);
                });

                executor.execute(() -> {
                        overdraftService.OverDraftEODActivites(accessToken, userProfile);
                });

                EODResponseDto eodResponseDto = new EODResponseDto();
                eodResponseDto.setRecordCount(disbursedLoans.size());
                eodResponseDto.setMessage("EOD Started");

                return ResponseEntity.ok(eodResponseDto);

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
                                BigDecimal penalty = BigDecimal.valueOf(productResponseDto.getResponseData().getChargeAndTaxResponse().getInterestRate()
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

        private void processInterestAccrualForDisbursedLoans(String accessToken, List<LoanModel> disbursedLoans,
                        EODRunTriggerDto eodRunTriggerDto) {

                EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                                disbursedLoans.size(), EOD_CUSTOMER_LOAN_ACCURALS);

                int count = 0;
                Boolean executorIsLast = false;

                for (LoanModel loan : disbursedLoans) {

                        UUID currentLoanId = loan.getLoanId();

                        if (count == disbursedLoans.size() - 1) {
                                executorIsLast = true;
                        }

                        Optional<EODRecordModel> eodRecordOptional = eodRecordRepository
                                        .findByLoanIdAndRunDateAndStatus(
                                                        loan.getLoanId(), LocalDateTime.now().toLocalDate(), "SUCCESS");

                        if (eodRecordOptional.isPresent()) {
                                log.info("EodActivitiesService | skipped : {} | EOD already run for today",
                                                loan.getLoanId());

                                EODLogDataDto eodLogDataDto = new EODLogDataDto();
                                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                eodLogDataDto.setHasEocRunEnded(executorIsLast);
                                eodLogDataDto.setActivityStatus("Successful");
                                eodLogDataDto.setLogMessage(String.format(
                                                "EodActivitiesService | skipped : {} | EOD already run for today for %s",
                                                loan.getLoanId()));
                                eodLogDataDto.setTotalSuccessful(1);
                                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                                .calculatedInterest(BigDecimal.ZERO)
                                                .accountNumber(loan.getLoanAccount())
                                                .interestAccuralLedgerCode(null)
                                                .interestIncomeLedgerCode(null)
                                                .build();

                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                logEODActivity(eodLogDataDto);

                                return;
                        }

                        calculateInterestAccrued(loan, accessToken, eodLogDataDtoTemplate, executorIsLast);

                        // check if loan is paid off
                        LoanRepaymentScheduleModel lastSchedule = loanRepaymentScheduleRepository
                                        .findLastRepaymentSchedule(loan.getLoanId());


                        if (lastSchedule.getPaymentStatus() == LoanRepaymentStatus.PAID && lastSchedule != null) {

                                closePaidOffLoans(loan.getLoanId(), accessToken, loan.getLoanAccount());

                                log.info("EodActivitiesService | skipped : {} | Loan fully paid off",
                                                loan.getLoanId());

                                EODLogDataDto eodLogDataDto = new EODLogDataDto();
                                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                eodLogDataDto.setHasEocRunEnded(executorIsLast);
                                eodLogDataDto.setActivityStatus("Successful");
                                eodLogDataDto.setLogMessage(String.format(
                                                "EodActivitiesService | Loan paid %s",
                                                loan.getLoanId()));
                                eodLogDataDto.setTotalSuccessful(1);
                                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                                .calculatedInterest(BigDecimal.ZERO)
                                                .accountNumber(loan.getLoanAccount())
                                                .interestAccuralLedgerCode(null)
                                                .interestIncomeLedgerCode(null)
                                                .build();

                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                logEODActivity(eodLogDataDto);

                                return;
                        }

                        count += 1;

                }

        }

        private void processEODForDueRepayments(String accessToken, List<LoanRepaymentScheduleModel> dueLoanRepayments,
                        EODRunTriggerDto eodRunTriggerDto) {

                EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                                dueLoanRepayments.size(), EOD_LOAN_REPAYMENTS);

                final int[] count = { 0 };

                dueLoanRepayments.forEach(dueLoanRepayment -> {

                        UUID currentLoanId = dueLoanRepayment.getLoanId();

                        try {
                                processRepayment(dueLoanRepayment, accessToken, eodLogDataDtoTemplate,
                                                dueLoanRepayments.size() - (count[0] + 1) == 0);

                                EODRecordModel eodRecord = new EODRecordModel();
                                eodRecord.setLoanId(currentLoanId);
                                eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                                eodRecord.setCreatedAt(LocalDateTime.now());
                                eodRecord.setStatus(EodStatus);

                                eodRecord.setInterestAccuralStatus(interestAccuralStatus);
                                eodRecord.setPerformanceClassificationStatus(performanceClassificationStatus);
                                eodRecord.setPenaltyAccuralStatus(penaltyAccuralStatus);
                                eodRecord.setPrincipalRepaymentStatus(principalRepaymentStatus);
                                eodRecord.setInterestRepaymentStatus(interestRepaymentStatus);
                                eodRecord.setPenaltyRepaymentStatus(penaltyRepaymentStatus);
                                eodRecord.setChargesRepaymentStatus(chargesRepaymentStatus);

                                eodRecord.setMessage(EodMessage);
                                eodRecord.setDataDump(EodDumoData);
                                eodRecord.setApprovedBy("SYSTEM");
                                eodRecord.setApprovedById(null);

                                eodRecordRepository.save(eodRecord);

                                Optional<LoanModel> loanModel = loanRepository.findByLoanId(currentLoanId);

                                LoanModel loan;

                                if (loanModel.isPresent()) {
                                        loan = loanModel.get();

                                        loan.setLastEodDate(LocalDateTime.now());
                                        loanRepository.save(loan);
                                }

                        } catch (Exception e) {
                                EodStatus = "FAILED";
                                EodMessage = "EodActivitiesService | Error porcessing repayment for loan ID ["
                                                + currentLoanId
                                                + "] ";
                                EodDumoData = e.getMessage();

                                log.error("EodActivitiesService | Error processing repayment for loan ID ["
                                                + currentLoanId + "]",
                                                e);

                                EODRecordModel eodRecord = new EODRecordModel();
                                eodRecord.setLoanId(currentLoanId);
                                eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                                eodRecord.setCreatedAt(LocalDateTime.now());
                                eodRecord.setStatus(EodStatus);

                                eodRecord.setInterestAccuralStatus(interestAccuralStatus);
                                eodRecord.setPerformanceClassificationStatus(performanceClassificationStatus);
                                eodRecord.setPenaltyAccuralStatus(penaltyAccuralStatus);
                                eodRecord.setPrincipalRepaymentStatus(principalRepaymentStatus);
                                eodRecord.setInterestRepaymentStatus(interestRepaymentStatus);
                                eodRecord.setPenaltyRepaymentStatus(penaltyRepaymentStatus);
                                eodRecord.setChargesRepaymentStatus(chargesRepaymentStatus);

                                eodRecord.setMessage(EodMessage);
                                eodRecord.setDataDump(EodDumoData);
                                eodRecord.setApprovedBy("SYSTEM");
                                eodRecord.setApprovedById(null);

                                eodRecordRepository.save(eodRecord);

                                Optional<LoanModel> loanModelOptional = loanRepository
                                                .findById(dueLoanRepayment.getLoanId());

                                if (loanModelOptional.isPresent()) {
                                        LoanModel loan = loanModelOptional.get();

                                        loan.setLastEodDate(LocalDateTime.now());
                                        loanRepository.save(loan);
                                }

                        } finally {
                                count[0] += 1;
                        }
                });
        }

        private EODLogDataDto initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto,
                        int totalCount, String activityName) {

                EODLogDataDto eodLogDataDtoTemplate = new EODLogDataDto();

                eodLogDataDtoTemplate.setEocRunId(eodRunTriggerDto.getEocRunId());
                eodLogDataDtoTemplate.setEocRunName(eodRunTriggerDto.getEocRunName());
                eodLogDataDtoTemplate.setStageId(eodRunTriggerDto.getStageId());
                eodLogDataDtoTemplate.setStageName(eodRunTriggerDto.getStageName());
                eodLogDataDtoTemplate.setModule(eodRunTriggerDto.getModule());
                eodLogDataDtoTemplate.setBranchCode(eodRunTriggerDto.getBranchCode());
                eodLogDataDtoTemplate.setBranchName(eodRunTriggerDto.getBranchName());
                eodLogDataDtoTemplate.setTotalNumberOfStages(eodRunTriggerDto.getTotalNumberOfStages());
                eodLogDataDtoTemplate.setTotalNumberOfActivities(eodRunTriggerDto.getTotalNumberOfActivities());
                eodLogDataDtoTemplate.setLogLevel("Info");
                eodLogDataDtoTemplate.setTotalCount(totalCount);

                eodLogDataDtoTemplate.setActivityId(UUID.randomUUID().toString());
                eodLogDataDtoTemplate.setActivityName(activityName);

                // Log EOD session start
                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                eodLogDataDto.setActivityStatus("Initiated");
                eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                logEODActivity(eodLogDataDto);

                return eodLogDataDtoTemplate;

        }

        private void logEODActivity(EODLogDataDto eodLogDataDto) {

                try {
                        EODLogDto eodLogDto = new EODLogDto();

                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        eodLogDto.setLogData(List.of(eodLogDataDto));

                        eodActivityLoggingClient.logEODActivity(eodLogDto);

                } catch (Exception ex) {
                        log.info("Error logging EOD activity {}", ex.getMessage());
                }

        }

        private void processRepayment(LoanRepaymentScheduleModel schedule, String accessToken,
                        EODLogDataDto eodLogDataDtoTemplate, Boolean executorIsLast) {

                log.info("EodActivitiesService | Processing repayment for loan ID [{}]", schedule.getLoanId());

                EodStatus = "SUCCESS";
                EodMessage = "EodActivitiesService | EOD run successfully for loan ID [" + schedule.getLoanId() + "]";
                EodDumoData = null;

                // UUID currentLoanId = schedule.getLoanId();
                LoanModel loan = loanRepository.findByLoanId(schedule.getLoanId()).get();

                // boolean isDue = schedule.getDueDate().isBefore(LocalDateTime.now())
                //                 || schedule.getDueDate().isEqual(LocalDateTime.now());
                // log.info("EodActivitiesService | check for filtering [{}] ", isDue);

                // if (!isDue) {
                //         return;

                // }

                BigDecimal amountPayable = BigDecimal.ZERO;

                try {
                        if (schedule.getPaymentStatus() != LoanRepaymentStatus.PAID) {

                                ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                                                .fetchAccountDetails(loan.getRepaymentAcct(),
                                                                CommonUtil.prependBearerToAccessToken(
                                                                                accessToken));

                                amountPayable = accountdetails.getBody().getValue().getClearedBalance()
                                        .subtract(accountdetails.getBody().getValue().getMinBalance());

                                if (amountPayable.compareTo(BigDecimal.ZERO) <= 0) {

                                        log.info("EodActivitiesService | skipped : {} | Insufficient balance in customer account",
                                                        loan.getRepaymentAcct());

                                        EodStatus = "FAILED";
                                        EodMessage = "Insufficient balance in customer account "
                                                        + loan.getRepaymentAcct() + " | balance "
                                                        + accountdetails.getBody().getValue()
                                                                        .getClearedBalance();
                                        EodDumoData = accountdetails.getBody().toString();

                                        interestRepaymentStatus = "FAILED | Insufficient balance in customer account";
                                        principalRepaymentStatus = "FAILED | Insufficient balance in customer account";
                                        penaltyRepaymentStatus = "FAILED | Insufficient balance in customer account";

                                } else {

                                        amountPayable = accountdetails.getBody().getValue().getClearedBalance()
                                                                .subtract(accountdetails.getBody().getValue().getMinBalance());

                                        BigDecimal totalOwed = schedule.getTotalAmount();
                                        BigDecimal totalInterestOwed = schedule.getInterest();
                                        BigDecimal totalPrincipalOwed = schedule.getPrincipal();

                                        BigDecimal totalChargesOwed = BigDecimal.ZERO;
                                        BigDecimal totalPenalty = BigDecimal.ZERO;
                                        BigDecimal totalTaxesOwed = BigDecimal.ZERO;
                                        BigDecimal totalTaxAppliedToChargesOnInterestRepayment = BigDecimal.ZERO;
                                        BigDecimal totalTaxAppliedToChargesOnInterestPrincipal = BigDecimal.ZERO;
                                        Map<String, BigDecimal> postedTaxChargeResultMap = new HashMap<>();

                                        ProductResponseDto productResponseDto = productDetails
                                                        .retrieveProductDetails(loan.getProductId());

                                        List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                                        List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                                        if (LoanRepaymentStatus.DUE == schedule.getPaymentStatus()) {
                                                // charges and taxes on interest repayments
                                                BigDecimal totalChargeAmountOnInterestRepayment = BigDecimal.ZERO;
                                                BigDecimal totalTaxAmountOnInterestRepayment = BigDecimal.ZERO;
                                                if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                        totalChargeAmountOnInterestRepayment = loanDisbursementService
                                                                        .getTotalChargesAmountPerAccountEvent(
                                                                                        productResponseDto,
                                                                                        INTEREST_REPAYMENT,
                                                                                        roundBigDecimalAmount(totalInterestOwed),
                                                                                        accessToken);
                                                        totalTaxAppliedToChargesOnInterestRepayment = loanDisbursementService
                                                                        .getTotalTaxAppliedToChargesPerAccountEvent(
                                                                                        productResponseDto,
                                                                                        INTEREST_REPAYMENT,
                                                                                        roundBigDecimalAmount(totalInterestOwed),
                                                                                        accessToken);
                                                        totalTaxAmountOnInterestRepayment = loanDisbursementService
                                                                        .getTotalTaxAmountPerAccountEvent(
                                                                                        productResponseDto,
                                                                                        INTEREST_REPAYMENT,
                                                                                        totalInterestOwed,
                                                                                        accessToken);
                                                }
                                                // charges and taxes on principal repayments
                                                BigDecimal totalChargeAmountOnInterestPrincipal = BigDecimal.ZERO;
                                                BigDecimal totalTaxAmountOnInterestPrincipal = BigDecimal.ZERO;
                                                if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                        totalChargeAmountOnInterestPrincipal = loanDisbursementService
                                                                        .getTotalChargesAmountPerAccountEvent(
                                                                                        productResponseDto,
                                                                                        PRINCIPAL_REPAYMENT,
                                                                                        roundBigDecimalAmount(totalPrincipalOwed),
                                                                                        accessToken);
                                                        totalTaxAppliedToChargesOnInterestPrincipal = loanDisbursementService
                                                                        .getTotalTaxAppliedToChargesPerAccountEvent(
                                                                                        productResponseDto,
                                                                                        PRINCIPAL_REPAYMENT,
                                                                                        roundBigDecimalAmount(totalPrincipalOwed),
                                                                                        accessToken);
                                                        totalTaxAmountOnInterestPrincipal = loanDisbursementService
                                                                        .getTotalTaxAmountPerAccountEvent(
                                                                                        productResponseDto,
                                                                                        PRINCIPAL_REPAYMENT,
                                                                                        totalPrincipalOwed,
                                                                                        accessToken);
                                                }

                                                totalTaxesOwed = totalTaxAppliedToChargesOnInterestRepayment
                                                                        .add(totalTaxAmountOnInterestRepayment)
                                                                        .add(totalTaxAppliedToChargesOnInterestPrincipal)
                                                                        .add(totalTaxAmountOnInterestPrincipal);
                                                totalChargesOwed = totalChargeAmountOnInterestRepayment.add(totalChargeAmountOnInterestPrincipal);

                                                schedule.setFees(totalChargesOwed);
                                                schedule.setTaxes(totalTaxesOwed);
                                                schedule = loanRepaymentScheduleRepository.save(schedule);
                                        }

                                        if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                                                totalOwed = schedule.getTotalAmount().subtract(schedule.getTotalAmountPaid());
                                                totalInterestOwed = schedule.getInterest().subtract(schedule.getInterestPaid());
                                                totalPrincipalOwed = schedule.getPrincipal().subtract(schedule.getPrincipalPaid());
                                                totalChargesOwed = (schedule.getFees().subtract(schedule.getFeesPaid()));
                                                totalTaxesOwed = (schedule.getTaxes().subtract(schedule.getTaxesPaid()));
                                        }

                                        if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {
                                                totalPenalty = (schedule.getPenalty().subtract(schedule.getPenaltyPaid()));
                                        }

                                        log.info("EodActivitiesService | Loan ID [{}] | Interest [{}] | Principal [{}]",
                                                        loan.getLoanId(), totalInterestOwed,
                                                        totalPrincipalOwed);

                                        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                                totalOwed = totalOwed.add(totalPenalty);
                                        }

                                        BigDecimal totalOwedChargesAndTaxes = totalChargesOwed.add(totalTaxesOwed);

                                        if (totalOwedChargesAndTaxes.compareTo(BigDecimal.ZERO) > 0
                                                        && totalOwedChargesAndTaxes.compareTo(amountPayable) < 0) {
                                                amountPayable = amountPayable.subtract(totalOwedChargesAndTaxes);
                                                try {
                                                        if (totalInterestOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                postInterestOrPrincipalRepaymentTaxToJournal(
                                                                                postedTaxChargeResultMap, loan,
                                                                                roundBigDecimalAmount(totalInterestOwed),
                                                                                INTEREST_REPAYMENT,
                                                                                schedule, productResponseDto,
                                                                                accessToken);
                                                                postInterestOrPrincipalChargesToJournal(
                                                                                postedTaxChargeResultMap, loan,
                                                                                productResponseDto,
                                                                                roundBigDecimalAmount(totalInterestOwed),
                                                                                INTEREST_REPAYMENT, schedule,
                                                                                accessToken);

                                                                CustomerJournalDto customerJournalDto = CustomerJournalDto
                                                                                .builder()
                                                                                .requestId(UUID.randomUUID()
                                                                                                .toString())
                                                                                .initiatedBy(loan
                                                                                                .getCreatedBy())
                                                                                .approvedBy(loan.getReviewedBy())
                                                                                .transactionCategory(
                                                                                                TRANSACTION_CATEGORY)
                                                                                .loanContractId(loan.getLoanId()
                                                                                                .toString())
                                                                                .transactionSource(
                                                                                                TRANSACTION_SOURCE)
                                                                                .transactionSubSource(
                                                                                                TRANSACTION_SUBSOURCE)
                                                                                .initiatedByBranchCode(loan
                                                                                                .getInitiatorBranch())
                                                                                .approvedByBranchCode(loan
                                                                                                .getReviewerBranch())
                                                                                .thirdPartySource(SYSTEM_NAME)
                                                                                .currencyCode(loan
                                                                                                .getCurrency())
                                                                                .approvedDate(getUTCDateTimeStamp())
                                                                                .initiatedDate(getUTCDateTimeStamp())
                                                                                .valueDate(getUTCDateTimeStamp())
                                                                                .loanContractId(loan
                                                                                                .getLoanAccount())
                                                                                .isFuture(false)
                                                                                .isCrossCurrency(true)
                                                                                .creditEntries(creditEntries)
                                                                                .debitEntries(debitEntries)
                                                                                .build();
                                                                loanDisbursementService
                                                                                .postJournalEntry(
                                                                                                customerJournalDto);

                                                        }

                                                        if (totalPrincipalOwed.compareTo(BigDecimal.ZERO) > 0) {
                                                                postInterestOrPrincipalRepaymentTaxToJournal(
                                                                                postedTaxChargeResultMap, loan,
                                                                                roundBigDecimalAmount(totalPrincipalOwed),
                                                                                PRINCIPAL_REPAYMENT,
                                                                                schedule, productResponseDto,
                                                                                accessToken);
                                                                postInterestOrPrincipalChargesToJournal(
                                                                                postedTaxChargeResultMap, loan,
                                                                                productResponseDto,
                                                                                roundBigDecimalAmount(totalPrincipalOwed),
                                                                                PRINCIPAL_REPAYMENT, schedule,
                                                                                accessToken);

                                                                CustomerJournalDto customerJournalDto = CustomerJournalDto
                                                                                .builder()
                                                                                .requestId(UUID.randomUUID()
                                                                                                .toString())
                                                                                .initiatedBy(loan
                                                                                                .getCreatedBy())
                                                                                .approvedBy(loan.getReviewedBy())
                                                                                .transactionCategory(
                                                                                                TRANSACTION_CATEGORY)
                                                                                .loanContractId(loan.getLoanId()
                                                                                                .toString())
                                                                                .transactionSource(
                                                                                                TRANSACTION_SOURCE)
                                                                                .transactionSubSource(
                                                                                                TRANSACTION_SUBSOURCE)
                                                                                .initiatedByBranchCode(loan
                                                                                                .getInitiatorBranch())
                                                                                .approvedByBranchCode(loan
                                                                                                .getReviewerBranch())
                                                                                .thirdPartySource(SYSTEM_NAME)
                                                                                .currencyCode(loan
                                                                                                .getCurrency())
                                                                                .approvedDate(getUTCDateTimeStamp())
                                                                                .initiatedDate(getUTCDateTimeStamp())
                                                                                .valueDate(getUTCDateTimeStamp())
                                                                                .loanContractId(loan
                                                                                                .getLoanAccount())
                                                                                .isFuture(false)
                                                                                .isCrossCurrency(true)
                                                                                .creditEntries(creditEntries)
                                                                                .debitEntries(debitEntries)
                                                                                .build();
                                                                loanDisbursementService
                                                                                .postJournalEntry(
                                                                                                customerJournalDto);
                                                        }

                                                        if (postedTaxChargeResultMap.get(POSTED_TAX_AMOUNT)
                                                                        .doubleValue() > 0) {
                                                                schedule.setTaxesPaid(postedTaxChargeResultMap
                                                                                .get(POSTED_TAX_AMOUNT));

                                                                chargesRepaymentStatus = "SUCCESS";
                                                        }

                                                        if (postedTaxChargeResultMap.get(POSTED_CHARGE_AMOUNT)
                                                                        .doubleValue() > 0) {
                                                                schedule.setFeesPaid(postedTaxChargeResultMap
                                                                                .get(POSTED_CHARGE_AMOUNT));

                                                                chargesRepaymentStatus = "SUCCESS";
                                                        }
                                                } catch (Exception e) {
                                                        log.error("EodActivitiesService | Error paying taxes and charges for loan ID ["
                                                                        + loan.getLoanId() + "]", e);

                                                        EodStatus = "FAILED";
                                                        EodMessage = "EodActivitiesService | Error paying taxes and charges for loan ID ["
                                                                        + loan.getLoanId() + "]";
                                                        EodDumoData = accountdetails.getBody().toString();

                                                        chargesRepaymentStatus = "FAILED | " + e.getMessage();

                                                        throw e;
                                                }
                                        }

                                        if (totalOwed.compareTo(amountPayable) < 0) {

                                                try {
                                                        postInterestPaymentJournal(loan,  roundBigDecimalAmount(totalInterestOwed),
                                                                        accessToken);
                                                        postPrincialPaymentJournal(loan, roundBigDecimalAmount(totalPrincipalOwed),
                                                                        accessToken);

                                                        if (totalPenalty.compareTo(BigDecimal.ZERO) > 0) {
                                                                postPenaltyPaymentJournal(loan, totalPenalty,
                                                                                accessToken);
                                                        }

                                                        schedule.setTotalAmountPaid(schedule.getTotalAmount());
                                                        schedule.setInterestPaid(schedule.getInterest());
                                                        schedule.setPrincipalPaid(schedule.getPrincipal());
                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PAID);

                                                        loanRepaymentScheduleRepository.save(schedule);

                                                        interestRepaymentStatus = "SUCCESS";
                                                        principalRepaymentStatus = "SUCCESS";

                                                } catch (Exception e) {
                                                        log.error("EodActivitiesService | Error paying interest for loan ID ["
                                                                        + loan.getLoanId() + "]", e);

                                                        EodStatus = "FAILED";
                                                        EodMessage = "EodActivitiesService | Error paying interest for loan ID ["
                                                                        + loan.getLoanId() + "]";
                                                        EodDumoData = accountdetails.getBody().toString();

                                                        interestRepaymentStatus = "FAILED | " + e.getMessage();
                                                        principalRepaymentStatus = "FAILED | " + e.getMessage();

                                                        throw e;
                                                }
                                        } else {

                                                log.error("EodActivitiesService | Attempting partial payment Total owed ["
                                                                + totalOwed + "] Payable amount + ["
                                                                + amountPayable
                                                                + "] for loan ID ["
                                                                + loan.getLoanId() + "]");

                                                if (amountPayable.compareTo(totalInterestOwed) > 0) {
                                                        amountPayable = amountPayable.subtract(totalInterestOwed);

                                                        try {
                                                                postInterestPaymentJournal(loan,
                                                                                roundBigDecimalAmount(totalInterestOwed),
                                                                                accessToken);
                                                                postPrincialPaymentJournal(loan, amountPayable,
                                                                                accessToken);

                                                                schedule.setTotalAmountPaid(amountPayable);
                                                                schedule.setInterestPaid(totalInterestOwed);
                                                                schedule.setPrincipalPaid(amountPayable);
                                                                schedule.setPaymentStatus(
                                                                                LoanRepaymentStatus.PARTIALLY_PAID);
                                                                loanRepaymentScheduleRepository.save(schedule);

                                                                interestRepaymentStatus = "SUCCESS";
                                                                principalRepaymentStatus = "SUCCESS | Partial Payment";

                                                        } catch (Exception e) {
                                                                log.error(
                                                                                "EodActivitiesService | Error paying partial interest and principal for loan ID ["
                                                                                                + loan.getLoanId()
                                                                                                + "]",
                                                                                e);

                                                                EodStatus = "FAILED";
                                                                EodMessage = "EodActivitiesService | Error paying partial interest for loan ID ["
                                                                                + loan.getLoanId() + "]";
                                                                EodDumoData = accountdetails.getBody()
                                                                                .toString();

                                                                interestRepaymentStatus = "FAILED | "
                                                                                + e.getMessage();
                                                                principalRepaymentStatus = "FAILED | "
                                                                                + e.getMessage();

                                                                throw e;
                                                        }

                                                } else {
                                                        try {
                                                                postInterestPaymentJournal(loan, amountPayable,
                                                                                accessToken);

                                                                schedule.setTotalAmountPaid(amountPayable);
                                                                schedule.setInterestPaid(amountPayable);
                                                                schedule.setPrincipalPaid(BigDecimal.ZERO);
                                                                schedule.setPaymentStatus(
                                                                                LoanRepaymentStatus.PARTIALLY_PAID);
                                                                loanRepaymentScheduleRepository.save(schedule);

                                                                interestRepaymentStatus = "SUCCESS | Partial payment";
                                                                principalRepaymentStatus = "FAILED | insufficient balance";

                                                        } catch (Exception e) {
                                                                log.error(
                                                                                "EodActivitiesService | Error paying partial interest and principal for loan ID ["
                                                                                                + loan.getLoanId()
                                                                                                + "]",
                                                                                e);

                                                                EodStatus = "FAILED";
                                                                EodMessage = "EodActivitiesService | Error paying partial interest for loan ID ["
                                                                                + loan.getLoanId() + "]";
                                                                EodDumoData = accountdetails.getBody()
                                                                                .toString();

                                                                interestRepaymentStatus = "FAILED | "
                                                                                + e.getMessage();
                                                                principalRepaymentStatus = "FAILED | "
                                                                                + e.getMessage();

                                                                throw e;
                                                        }
                                                }

                                        }

                                }
                        }

                        EODLogDataDto eodLogDataDto = new EODLogDataDto();

                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);
                        eodLogDataDto.setActivityStatus("Successful");
                        eodLogDataDto.setTotalSuccessful(1);

                        eodLogDataDto.setLogMessage(String.format("Principal Repayment for %s: %s",
                                        loan.getLoanAccount(), principalRepaymentStatus));
                        eodLogDataDto.setHasEocRunEnded(executorIsLast);

                        eodLogDataDto.setActivityName(EOD_LOAN_REPAYMENTS);
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                        .accountNumber(loan.getRepaymentAcct())
                                        .principalRepaymentLedgerCode(loan.getLoanAccount())
                                        .repaymentAmount(amountPayable)
                                        .build();

                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                        logEODActivity(eodLogDataDto);

                } catch (Exception ex) {

                        EODLogDataDto eodLogDataDto = new EODLogDataDto();

                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                        eodLogDataDto.setActivityStatus("Failed");
                        eodLogDataDto.setTotalFailed(1);

                        eodLogDataDto.setLogMessage(String.format("Principal Repayment for %s: %s",
                                        loan.getLoanAccount(), principalRepaymentStatus));
                        eodLogDataDto.setHasEocRunEnded(executorIsLast);

                        eodLogDataDto.setActivityName(EOD_LOAN_REPAYMENTS);
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                        .accountNumber(loan.getRepaymentAcct())
                                        .principalRepaymentLedgerCode(loan.getLoanAccount())
                                        .repaymentAmount(amountPayable)
                                        .build();

                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                        logEODActivity(eodLogDataDto);

                        throw ex;
                }

        }

        ///////////////////////////////////////////////////////////////////////////////////////////////////

        public Map<String, BigDecimal> postInterestOrPrincipalChargesToJournal(Map<String, BigDecimal> postedTaxChargeResultMap,
                                                                               final LoanModel loan, final ProductResponseDto productResponseDto, BigDecimal amount,
                                                                               String eventName, final LoanRepaymentScheduleModel scheduleModel, final String accessToken) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
                        ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto
                                        .getResponseData()
                                        .getChargeAndTaxResponse();
                        if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                                                .filter((entry) -> entry.getApplicableType()
                                                                .equals(ChargeAndTaxApplicableType.Charges)
                                                                && entry.getEvent().equalsIgnoreCase(eventName))
                                                .forEach((charge) -> {
                                                        ChargeResponseBodyDto chargeResponseBodyDto = chargeDetailsRetriever
                                                                        .retrieveChargeDetails(
                                                                                        charge.getEventId(),
                                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                                        accessToken));
                                                        BigDecimal totalPayableCharge = loanDisbursementService
                                                                        .calculateTotalPayableChargesOnLoan(
                                                                                        chargeResponseBodyDto.getData()
                                                                                                        .getCharge_value(),
                                                                                        amount);

                                                        postedTaxChargeResultMap.put(POSTED_CHARGE_AMOUNT,
                                                                        postedTaxChargeResultMap.getOrDefault(
                                                                                        POSTED_CHARGE_AMOUNT, BigDecimal.ZERO).add(totalPayableCharge));

                                                        // If charge is > 0 then create a journal for the charge
                                                        String revenueLedger = findAccountLedgerByLedgerType(
                                                                        chargeResponseBodyDto.getData()
                                                                                        .getCharge_impacted_ledgers(),
                                                                        LedgerTypeEnum.Revenue).getLedger_code();
                                                        if (totalPayableCharge.compareTo(BigDecimal.ZERO) > 0) {
                                                                String currency = chargeResponseBodyDto.getData()
                                                                                .getCurrency();
                                                                CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(roundBigDecimalAmount(totalPayableCharge))
                                                                                .creditNarration(eventName + " | "
                                                                                                + charge.getChargeName()
                                                                                                + " | for loan repayment schedule ID ["
                                                                                                + scheduleModel.getId()
                                                                                                + "]")
                                                                                .creditAccountNumber(revenueLedger)
                                                                                .build();

                                                                // create debit entry - that will later be posted to the
                                                                // journal
                                                                CustomerJournalDto.DebitEntries chargeDebitEntry = CustomerJournalDto.DebitEntries
                                                                                .builder()
                                                                                .debitAmount(roundBigDecimalAmount(totalPayableCharge))
                                                                                .debitNarration(eventName + " | "
                                                                                                + charge.getChargeName())
                                                                                .debitAccountNumber(
                                                                                                loan.getDisburseAcct())
                                                                                .build();

                                                                creditEntries.add(chargeCreditEntry);
                                                                debitEntries.add(chargeDebitEntry);

                                                                // if this charge is subject to tax, then calculate the
                                                                // tax amount and create a
                                                                // journal for each of the applicable tax.
                                                                chargeResponseBodyDto.getData()
                                                                                .getCharge_applicable_taxes().stream()
                                                                                .forEach((applicableTax) -> {

                                                                                        TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever
                                                                                                        .retrieveTaxDetails(
                                                                                                                        applicableTax.getTax_id(),
                                                                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                                                                        accessToken));
                                                                                        BigDecimal totalPayableTax = loanDisbursementService
                                                                                                        .calculateTotalPayableTaxChargeOnLoan(
                                                                                                                        taxResponseBodyDto
                                                                                                                                        .getData()
                                                                                                                                        .getTax_values(),
                                                                                                                                        totalPayableCharge);
                                                                                        postedTaxChargeResultMap.put(
                                                                                                        POSTED_TAX_AMOUNT,
                                                                                                        postedTaxChargeResultMap
                                                                                                                        .getOrDefault(POSTED_TAX_AMOUNT,
                                                                                                                                        BigDecimal.ZERO).add(totalPayableTax));

                                                                                        if (totalPayableTax
                                                                                                        .intValue() > 0) {
                                                                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries
                                                                                                                .builder()
                                                                                                                .creditAmount(roundBigDecimalAmount(totalPayableTax))
                                                                                                                .creditNarration(
                                                                                                                                eventName + " | Tax charged on "
                                                                                                                                                + charge.getChargeName()
                                                                                                                                                + " | for loan repayment schedule ID ["
                                                                                                                                                + scheduleModel.getId()
                                                                                                                                                + "]")
                                                                                                                .creditAccountNumber(
                                                                                                                                taxResponseBodyDto
                                                                                                                                                .getData()
                                                                                                                                                .getTax_impacted_ledgers()
                                                                                                                                                .get(0)
                                                                                                                                                .getLedger_code())
                                                                                                                .build();

                                                                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries
                                                                                                                .builder()
                                                                                                                .debitAmount(roundBigDecimalAmount(totalPayableTax))
                                                                                                                .debitNarration(eventName
                                                                                                                                + " | Tax charged on "
                                                                                                                                + charge.getChargeName())
                                                                                                                .debitAccountNumber(
                                                                                                                                revenueLedger)
                                                                                                                .build();

                                                                                                creditEntries.add(
                                                                                                                taxCreditEntry);
                                                                                                debitEntries.add(
                                                                                                                taxDebitEntry);
                                                                                        }
                                                                                });
                                                        }
                                                });
                        }
                }
                return postedTaxChargeResultMap;
        }

        public Map<String, BigDecimal> postInterestOrPrincipalRepaymentTaxToJournal(
                        Map<String, BigDecimal> postedTaxChargeResultMap, LoanModel loan, final BigDecimal amount,
                        String eventName,
                        LoanRepaymentScheduleModel scheduleModel, final ProductResponseDto productResponseDto,
                        final String accessToken) {

                if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
                        ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto
                                        .getResponseData()
                                        .getChargeAndTaxResponse();
                        if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                                // for interest repayment
                                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                                                .filter((entry) -> entry.getApplicableType()
                                                                .equals(ChargeAndTaxApplicableType.Taxes)
                                                                && entry.getEvent().equalsIgnoreCase(eventName))
                                                .forEach((tax) -> {
                                                        TaxResponseBodyDto taxResponseBodyDto = taxDetailRetriever
                                                                        .retrieveTaxDetails(
                                                                                        tax.getEventId(),
                                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                                        accessToken));
                                                        BigDecimal taxAmt = loanDisbursementService
                                                                        .calculateTotalPayableTaxChargeOnLoan(
                                                                                        taxResponseBodyDto.getData()
                                                                                                        .getTax_values(),
                                                                                        amount);
                                                        postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT,
                                                                        postedTaxChargeResultMap.getOrDefault(
                                                                                        POSTED_TAX_AMOUNT, BigDecimal.ZERO).add(taxAmt));

                                                        // If totalPayableTax is > 0 then create a journal
                                                        if (taxAmt.intValue() > 0) {
                                                                String currency = taxResponseBodyDto.getData()
                                                                                .getCurrency();
                                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(roundBigDecimalAmount(taxAmt))
                                                                                .creditNarration(eventName + " | "
                                                                                                + tax.getChargeName()
                                                                                                + " | for loan repayment schedule ID ["
                                                                                                + scheduleModel.getId()
                                                                                                + "]")
                                                                                .creditAccountNumber(taxResponseBodyDto
                                                                                                .getData()
                                                                                                .getTax_impacted_ledgers()
                                                                                                .get(0)
                                                                                                .getLedger_code())
                                                                                .build();

                                                                CustomerJournalDto.DebitEntries taxDebitEntry = CustomerJournalDto.DebitEntries
                                                                                .builder()
                                                                                .debitAmount(roundBigDecimalAmount(taxAmt))
                                                                                .debitNarration(eventName + " | "
                                                                                                + tax.getChargeName())
                                                                                .debitAccountNumber(
                                                                                                loan.getDisburseAcct())
                                                                                .build();

                                                                CustomerJournalDto customerJournalDto = CustomerJournalDto
                                                                                .builder()
                                                                                .requestId(UUID.randomUUID().toString())
                                                                                .initiatedBy(scheduleModel
                                                                                                .getCreatedBy())
                                                                                .approvedBy(loan.getReviewedBy())
                                                                                .transactionCategory(
                                                                                                TRANSACTION_CATEGORY)
                                                                                .loanContractId(loan.getLoanId()
                                                                                                .toString())
                                                                                .transactionSource(TRANSACTION_SOURCE)
                                                                                .transactionSubSource(
                                                                                                TRANSACTION_SUBSOURCE)
                                                                                .initiatedByBranchCode(loan
                                                                                                .getInitiatorBranch())
                                                                                .approvedByBranchCode(loan
                                                                                                .getReviewerBranch())
                                                                                .thirdPartySource(SYSTEM_NAME)
                                                                                .currencyCode(currency)
                                                                                .approvedDate(getUTCDateTimeStamp())
                                                                                .initiatedDate(getUTCDateTimeStamp())
                                                                                .valueDate(getUTCDateTimeStamp())
                                                                                .loanContractId(loan.getLoanAccount())
                                                                                .isFuture(false)
                                                                                .isCrossCurrency(true)
                                                                                .creditEntries(List.of(taxCreditEntry))
                                                                                .debitEntries(List.of(taxDebitEntry))
                                                                                .build();
                                                                loanDisbursementService
                                                                                .postJournalEntry(customerJournalDto);
                                                        }
                                                });
                        }
                }
                return postedTaxChargeResultMap;
        }

        private void postInterestPaymentJournal(LoanModel loan, BigDecimal amountPaid, String accessToken) {

                log.info("EodActivitiesService | Processing interest payment for Approver branch [{}]",
                                loan.getReviewerBranch());

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                try {
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(loan.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.InterestRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Interest Payment | Loan ID ["
                                                                        + loan.getLoanId() + "]")
                                                        .creditAmount(roundBigDecimalAmount(amountPaid))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                                        .debitAmount(roundBigDecimalAmount(amountPaid))
                                        .build();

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

                        penaltyAccuralStatus = "SUCCESS";

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);
                        penaltyAccuralStatus = "FAILED | " + e.getMessage();

                        throw e;
                }
        }

        private void postPenaltyPaymentJournal(LoanModel loan, BigDecimal penalty, String accessToken) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                try {
                        // get loan product accounting entry details
                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(loan.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.PenaltyRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Penalty Repayment | Loan ID ["
                                                                        + loan.getLoanId() + "]")
                                                        .creditAmount(roundBigDecimalAmount(penalty))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                                        .debitAmount(roundBigDecimalAmount(penalty))
                                        .build();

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
                                        .debitEntries(List.of(debitEntries))
                                        .build();

                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(customerJournalDto);
                        log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                        penaltyRepaymentStatus = "SUCCESS";

                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);
                        penaltyRepaymentStatus = "FAILED | " + e.getMessage();

                        throw e;
                }
        }

        private void postPrincialPaymentJournal(LoanModel loan, BigDecimal amountPaid, String accessToken) {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();

                try {

                        ProductResponseDto productResponseDto = productDetails
                                        .retrieveProductDetails(loan.getProductId());
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                        productResponseDto.getResponseData().getAccountingEntry(),
                                        AccountEventEnum.PrincipalRepayment);

                        accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Credit")) {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Principal Payment | Loan ID ["
                                                                        + loan.getLoanId() + "]")
                                                        .creditAmount(roundBigDecimalAmount(amountPaid))
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                                        .debitAmount(roundBigDecimalAmount(amountPaid))
                                        .build();

                        CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                        .requestId(UUID.randomUUID().toString())
                                        .initiatedBy(loan.getCreatedBy())
                                        .approvedBy(loan.getReviewedBy())
                                        .transactionCategory(TRANSACTION_CATEGORY)
                                        .transactionSource(TRANSACTION_SOURCE)
                                        .loanContractId(loan.getLoanId().toString())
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
                                                                .debitAmount(roundBigDecimalAmount(schedule.getInterestAccrued()))
                                                                .build();

                                                debitEntries.add(debitEntry);
                                        } else {
                                                CreditEntries creditEntry = CreditEntries.builder()
                                                                .creditAccountNumber(ledger.getAccountNumber())
                                                                .creditNarration("Interest Accrued | Loan ID ["
                                                                                + loan.getLoanId() + "]")
                                                                .creditAmount(roundBigDecimalAmount(schedule.getInterest()))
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

        public void calculateInterestAccrued(LoanModel loan, String accessToken,
                        EODLogDataDto eodLogDataDtoTemplate, Boolean executorIsLast) {
                // calculate interest accured for the day

                log.info("EodActivitiesService | calculating Interest accured for loan | Loan ID: {}",
                                loan.getLoanId());
                List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                                .findByLoanIdOrderByDueDateAsc(loan.getLoanId());

                String errorMsg = null;
                BigDecimal accrueInterest = BigDecimal.ZERO;
                BigDecimal currentInterestAccrued = BigDecimal.ZERO;
                Pair<List<DebitEntries>, List<CreditEntries>> accountingEntries = null;

                int j = 0;
                while (j < loanRepaymentSchedule.size()) {

                        try {

                                int i = j++; // increment j after assigning to i for use in the loop
                                accrueInterest = BigDecimal.ZERO;
                                currentInterestAccrued = loanRepaymentSchedule.get(i).getInterestAccrued() != null ? BigDecimal.ZERO
                                                : loanRepaymentSchedule.get(i).getInterestAccrued();

                                if (loanRepaymentSchedule.get(i).getPaymentStatus() == LoanRepaymentStatus.PAID) {
                                        return;
                                }

                                // check if loan need interest accural
                                if (loanRepaymentSchedule.get(i).getInterest() == null
                                                || loanRepaymentSchedule.get(i).getInterest().compareTo(BigDecimal.ZERO) == 0.0) {
                                        return;
                                }

                                // check if interest has been fully accured for the schedule except the last
                                if (currentInterestAccrued.compareTo(loanRepaymentSchedule.get(i)
                                                .getInterest()) >= 0 && ((i + 1) != loanRepaymentSchedule.size())) {
                                        return;
                                }

                                EffectiveLoanDetailsDto effectiveLoanDetails = LoanRepaymentScheduleService
                                                .getEffectiveLoanDetails(loan);

                                // get days left to due date
                                Boolean isPastDue = false;
                                Long daysToDueDate = ChronoUnit.DAYS.between(LocalDateTime.now(),
                                                loanRepaymentSchedule.get(i).getDueDate());

                                if (daysToDueDate < 0) {
                                        isPastDue = true;
                                        daysToDueDate = Math.abs(daysToDueDate);
                                }

                                switch (loan.getRepaymentFrequency()) {
                                        case DAILY:
                                                accrueInterest = effectiveLoanDetails.getDailyRate()
                                                        .multiply(loan.getPrincipal());
                                                break;
                                        case WEEKLY:
                                                if (isPastDue) {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(CommonUtil.DAYS_IN_WEEK), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                        .multiply(BigDecimal.valueOf(daysToDueDate + CommonUtil.DAYS_IN_WEEK));
                                                } else {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(CommonUtil.DAYS_IN_WEEK), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                        .multiply(BigDecimal.valueOf(Math.abs(CommonUtil.DAYS_IN_WEEK - daysToDueDate)));
                                                }
                                                break;
                                        case MONTHLY:
                                                if (isPastDue) {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.DAYS_IN_MONTH), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(daysToDueDate + CommonUtil.DAYS_IN_MONTH));
                                                } else {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.DAYS_IN_MONTH), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(Math.abs(CommonUtil.DAYS_IN_MONTH - daysToDueDate)));
                                                }
                                                break;
                                        case QUARTERLY:
                                                if (isPastDue) {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.MONTHS_IN_QUARTER), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(daysToDueDate + CommonUtil.MONTHS_IN_QUARTER));
                                                } else {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.MONTHS_IN_QUARTER), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(Math.abs(CommonUtil.MONTHS_IN_QUARTER - daysToDueDate)));
                                                }

                                                break;

                                        case BI_ANNUALLY:
                                                if (isPastDue) {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.MONTHS_IN_HALF_YEAR), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(daysToDueDate + CommonUtil.MONTHS_IN_HALF_YEAR));
                                                } else {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.MONTHS_IN_HALF_YEAR), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(Math.abs(CommonUtil.MONTHS_IN_HALF_YEAR - daysToDueDate)));

                                                }
                                                //TODO: Confirm from Mayowa if this is a bug or was intentional
//                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
//                                                                * loan.getPrincipal().doubleValue())
//                                                                / (CommonUtil.DAYS_IN_MONTH
//                                                                                * CommonUtil.MONTHS_IN_HALF_YEAR))
//                                                                * daysToDueDate;

                                                break;
                                        case ANNUALLY:
                                                if (isPastDue) {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.MONTHS_IN_YEAR), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(daysToDueDate + CommonUtil.MONTHS_IN_YEAR));
                                                } else {
                                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(CommonUtil.MONTHS_IN_YEAR), DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                                                                .multiply(BigDecimal.valueOf(Math.abs(CommonUtil.MONTHS_IN_YEAR - daysToDueDate)));

                                                }
                                                break;

                                        case CUSTOM:
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(loan.getCustomTenor() * CommonUtil.convertCustomTenorToDays(
                                                                                                loan.getCustomTenorDuration()) * daysToDueDate), DECIMAL_RESOLUTION, RoundingMode.HALF_UP));
                                                break;

                                }

                                loanRepaymentSchedule.get(i).setInterestAccrued(accrueInterest);
                                loanRepaymentScheduleRepository.save(loanRepaymentSchedule.get(i));

                                if (BigDecimal.ZERO.equals(accrueInterest)) {
                                        log.info(
                                                        "EodActivitiesService | Zero interested calculated for loan, journal skipping | Loan ID: {} | Interest [{}]",
                                                        loan.getLoanId(), accrueInterest);
                                        return;
                                }

                                log.info(
                                                "EodActivitiesService | calculated Interest accured for loan | Loan ID: {} | Interest [{}]",
                                                loan.getLoanId(), accrueInterest);

                                accountingEntries = postInterestAccural(loan, accrueInterest.subtract(currentInterestAccrued), accessToken
                                );
                                interestAccuralStatus = "SUCCESS";

                                AccuralRecordModel accuralRecord = new AccuralRecordModel();
                                accuralRecord.setLoanId(loan.getLoanId());
                                accuralRecord.setAmount(accrueInterest.subtract(currentInterestAccrued));
                                accuralRecord.setAccuralDate(LocalDateTime.now());
                                accuralRecord.setType("INTEREST ACCRUAL");
                                accuralRecord.setDescription("Interest Accrual for loan ID [" + loan.getLoanId() + "]");

                                accuralRecordRepository.save(accuralRecord);

                        } catch (Exception e) {
                                log.error("Error accruing loans", e);
                                interestAccuralStatus = "FAILED | " + e.getMessage();

                                errorMsg = interestAccuralStatus;

                                log.error(
                                                "EodActivitiesService | Error processsing interest accrual for loan ID ["
                                                                + loan.getLoanId() + "]",
                                                e);

                                EodStatus = "FAILED";
                                EodMessage = "EodActivitiesService | Error processing interest accrual for loan ID ["
                                                + loan.getLoanId()
                                                + "] ";
                                EodDumoData = e.getMessage();

                                EODRecordModel eodRecord = new EODRecordModel();
                                eodRecord.setLoanId(loan.getLoanId());
                                eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
                                eodRecord.setCreatedAt(LocalDateTime.now());
                                eodRecord.setStatus(EodStatus);

                                eodRecord.setInterestAccuralStatus(interestAccuralStatus);
                                eodRecord.setPerformanceClassificationStatus(performanceClassificationStatus);
                                eodRecord.setPenaltyAccuralStatus(penaltyAccuralStatus);
                                eodRecord.setPrincipalRepaymentStatus(principalRepaymentStatus);
                                eodRecord.setInterestRepaymentStatus(interestRepaymentStatus);
                                eodRecord.setPenaltyRepaymentStatus(penaltyRepaymentStatus);
                                eodRecord.setChargesRepaymentStatus(chargesRepaymentStatus);

                                eodRecord.setMessage(EodMessage);
                                eodRecord.setDataDump(EodDumoData);
                                eodRecord.setApprovedBy("SYSTEM");
                                eodRecord.setApprovedById(null);

                                eodRecordRepository.save(eodRecord);

                                loan.setLastEodDate(LocalDateTime.now());
                                loanRepository.save(loan);
                        } finally {

                                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                eodLogDataDto.setHasEocRunEnded(executorIsLast);

                                if (StringUtils.isNotEmpty(interestAccuralStatus)
                                                && interestAccuralStatus.contains("SUCCESS")) {
                                        eodLogDataDto.setActivityStatus("Successful");
                                        eodLogDataDto.setLogMessage(String.format("Interest Accrued for %s",
                                                        loan.getLoanAccount()));
                                        eodLogDataDto.setTotalSuccessful(1);

                                } else {
                                        eodLogDataDto.setActivityStatus("Failed");
                                        eodLogDataDto.setLogMessage(String.format("Failed to accrue interest for %s",
                                                        loan.getLoanAccount()));
                                        eodLogDataDto.setTotalFailed(1);

                                }

                                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                                .calculatedInterest(accrueInterest.subtract(currentInterestAccrued))
                                                .accountNumber(loan.getLoanAccount())
                                                .interestAccuralLedgerCode(accountingEntries != null ? accountingEntries
                                                                .getLeft().stream()
                                                                .map(DebitEntries::getDebitAccountNumber)
                                                                .collect(Collectors.joining(", ")) : "")
                                                .interestIncomeLedgerCode(accountingEntries != null ? accountingEntries
                                                                .getRight().stream()
                                                                .map(CreditEntries::getCreditAccountNumber)
                                                                .collect(Collectors.joining(", ")) : "")
                                                .reasonForFailure(errorMsg)
                                                .build();

                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                logEODActivity(eodLogDataDto);
                        }

                }
        }

        private Pair<List<DebitEntries>, List<CreditEntries>> postInterestAccural(LoanModel loan, BigDecimal interestAccrued, String accessToken) throws Exception {

                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                // get loan product accounting entry details
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(
                                loan.getProductId());

                log.info("EodActivitiesService | productResponseDto | {}",
                                objectMapper.writeValueAsString(productResponseDto.getResponseData()));

                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                productResponseDto.getResponseData().getAccountingEntry(),
                                AccountEventEnum.InterestAccrual);

                if (!accountingEntry.isPresent()) {
                        log.error("EodActivitiesService | No accounting entry found for interest accrual | Loan ID: {}",
                                        loan.getLoanId());
                        return null;
                }

                accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                        if (ledger.getType().equalsIgnoreCase("Debit")) {
                                DebitEntries debitEntry = DebitEntries.builder()
                                                .debitAccountNumber(ledger.getAccountNumber())
                                                .debitNarration("Interest Accrued | Loan ID [" + loan.getLoanId() + "]")
                                                .debitAmount(roundBigDecimalAmount(interestAccrued))
                                                .build();

                                debitEntries.add(debitEntry);
                        } else {
                                CreditEntries creditEntry = CreditEntries.builder()
                                                .creditAccountNumber(ledger.getAccountNumber())
                                                .creditNarration(
                                                                "Interest Accrued | Loan ID [" + loan.getLoanId() + "]")
                                                .creditAmount(roundBigDecimalAmount(interestAccrued))
                                                .build();

                                creditEntries.add(creditEntry);
                        }

                });

                CustomerJournalDto customerJournalDto = CustomerJournalDto.builder()
                                .requestId(UUID.randomUUID().toString())
                                .initiatedBy(loan.getCreatedBy())
                                .approvedBy(loan.getReviewedBy())
                                .loanContractId(loan.getLoanId().toString())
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
                                .loanContractId(loan.getLoanAccount())
                                .isFuture(false)
                                .isCrossCurrency(true)
                                .creditEntries(creditEntries)
                                .debitEntries(debitEntries)
                                .build();

                // Post Journal accrued to customer account
                journalResponseStatus = loanDisbursementService.postJournalEntry(customerJournalDto);
                log.info("EodActivitiesService | Interest accured journal posted | {}",
                                journalResponseStatus.getJournal_response_body());

                return new ImmutablePair<>(debitEntries, creditEntries);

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

                        performanceClassificationStatus = "SUCCESS";
                }

        }

        private void closePaidOffLoans(UUID loanId, String accessToken, String loanAccount) {

                try {

                        LoanModel loan = loanRepository.findById(loanId).get();
                        loan.setStatus(LoanStatus.CLOSED_PAID_OFF);
                        loanRepository.save(loan);

                        // get loan accountUUID from loan account number
                        ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                                        .fetchAccountDetails(loanAccount,
                                                        CommonUtil.prependBearerToAccessToken(accessToken));

                        log.info("Close paid off loan | Account Details: {}",
                                        objectMapper.writeValueAsString(accountdetails));

                        if (accountdetails.getBody().getValue() == null) {
                                throw new NotFoundException("Account not found");
                        }

                        UUID accountUUID = accountdetails.getBody().getValue().getAccountUUID();

                        // set account to post no debit
                        AccountUpdateRequestDto accountUpdateRequestDto = new AccountUpdateRequestDto();
                        accountUpdateRequestDto.setAccountUuid(accountUUID.toString());
                        accountUpdateRequestDto.setPnd(true);
                        accountUpdateRequestDto.setPnc(true);
                        accountUpdateRequestDto.setAccountStatus("CLOSED");
                        log.info("EodActivitiesService | Set account to close paid off loan account: {}",
                                        objectMapper.writeValueAsString(accountUpdateRequestDto));
                        ResponseEntity<AccountUpdateResponseDto> response = accountManagementClient
                                        .updateAccount(accountUpdateRequestDto, accessToken);

                } catch (Exception e) {
                        log.error("EodActivitiesService | close paid off loan | Error setting account status to close : {}",
                                        e.getMessage());
                }

        }

        public List<EODRecordModel> getRecords() {
                return eodRecordRepository.findAll();
        }
}

package com.bazaratech.seabaas.services;

import static com.bazaratech.seabaas.constants.Constants.*;
import static com.bazaratech.seabaas.util.CommonUtil.findAccountLedgerByLedgerType;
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
import org.apache.commons.lang3.SerializationUtils;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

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

        private UUID CurrentLoanId = null;
        private JournalResponseStatus journalResponseStatus;
        Map<String, String> changedFields = new HashMap<>();

        private ThreadPoolExecutor executor;
        private ExecutorService executorService;

        public EODService(LoanRepository loanRepository,
                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                        EODRecordRepository eodRecordRepository, LoanDisbursementService loanDisbursementService,
                        final LoanRequestRepository loanRequestRepository,
                        AccountRetrieverClient accountRetrieverClient, RetrieveProductCreditFactoryDetails productDetails,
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
                        updateLoanRepaymentStatus(accessToken);
                        processScheduledDisbursement(accessToken, loanMap, httpServletRequest, auditMetaInfoDto);
                        processDisbursedLoans(accessToken, disbursedLoans, eodRunTriggerDto);
                        overdraftService.OverDraftEODActivites(accessToken, userProfile);

                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, accessToken, userProfile,
                                        httpServletRequest, "",
                                        "", startTime, "run-eod-service", changedFields.toString(),
                                        auditMetaInfoDto.getDebitAccountLedgers(),
                                        auditMetaInfoDto.getCreditAccountLedgers(),
                                        auditMetaInfoDto.getLoanEntryInformation(),
                                        auditMetaInfoDto.getLoanAmount(), auditMetaInfoDto.getLoanProduct());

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
                                Double penalty = (productResponseDto.getResponseData().getChargeAndTaxResponse()
                                                .getInterestRate()
                                                / 100) * schedule.getInterestAccrued();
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

        private void processDisbursedLoans(String accessToken, List<LoanModel> disbursedLoans,
                        EODRunTriggerDto eodRunTriggerDto) {

                Map<String, EODLogDataDto> eodLogDataDtoTemplates = initializeEODActivityLogging(eodRunTriggerDto,
                                disbursedLoans.size());

                int count = 0;
                Boolean executorIsLast = false;

                for(LoanModel loan : disbursedLoans) {

                        if (count == disbursedLoans.size()-1){
                                executorIsLast = true;
                        }
                
                        Optional<EODRecordModel> eodRecordOptional = eodRecordRepository
                                        .findByLoanIdAndRunDateAndStatus(
                                                        loan.getLoanId(), LocalDateTime.now().toLocalDate(), "SUCCESS");

                        if (eodRecordOptional.isPresent()) {
                                log.info("EodActivitiesService | skipped : {} | EOD already run for today",
                                                loan.getLoanId());

                                EODLogDataDto eodLogDataDto = SerializationUtils
                                                .clone(eodLogDataDtoTemplates.get(EOD_CUSTOMER_LOAN_ACCURALS));

                                eodLogDataDto.setActivityName(EOD_CUSTOMER_LOAN_ACCURALS);
                                eodLogDataDto.setHasEocRunEnded(executorIsLast);
                                eodLogDataDto.setActivityStatus("Successful");
                                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | skipped : {} | EOD already run for today for %s",
                                loan.getLoanId()));
                                eodLogDataDto.setTotalSuccessful(1);
                                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                                .calculatedInterest(0)
                                                .accountNumber(loan.getLoanAccount())
                                                .interestAccuralLedgerCode(null)
                                                .interestIncomeLedgerCode(null)
                                                .build();

                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                logEODActivity(eodLogDataDto);

                                return;
                        }

                        // check if loan is paid off

                        LoanRepaymentScheduleModel lastSchedule = loanRepaymentScheduleRepository
                                        .findLastRepaymentSchedule(loan.getLoanId());

                        if (lastSchedule == null) {
                                log.info("EodActivitiesService | skipped : {} | No repayment schedule to process",
                                                loan.getLoanId());
                                                EODLogDataDto eodLogDataDto = SerializationUtils
                                                .clone(eodLogDataDtoTemplates.get(EOD_CUSTOMER_LOAN_ACCURALS));

                                eodLogDataDto.setActivityName(EOD_CUSTOMER_LOAN_ACCURALS);
                                eodLogDataDto.setHasEocRunEnded(executorIsLast);
                                eodLogDataDto.setActivityStatus("Successful");
                                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | No repayment schedule to process for %s",
                                loan.getLoanId()));
                                eodLogDataDto.setTotalSuccessful(1);
                                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                                .calculatedInterest(0)
                                                .accountNumber(loan.getLoanAccount())
                                                .interestAccuralLedgerCode(null)
                                                .interestIncomeLedgerCode(null)
                                                .build();

                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                logEODActivity(eodLogDataDto);
                                return;
                        }

                        if (lastSchedule.getPaymentStatus() == LoanRepaymentStatus.PAID) {
                                closePaidOffLoans(loan.getLoanId(), accessToken, loan.getLoanAccount());
                        }

                        try {
                                calculateInterestAccured(loan, accessToken, eodLogDataDtoTemplates, executorIsLast);

                        } catch (Exception e) {
                                log.error(
                                                "EodActivitiesService | Error processsing interest accrual for loan ID ["
                                                                + loan.getLoanId() + "]",
                                                e);

                                EodStatus = "FAILED";
                                EodMessage = "EodActivitiesService | Error processing interest accrual for loan ID ["
                                                + loan.getLoanId()
                                                + "] ";
                                EodDumoData = e.getMessage();
                                CurrentLoanId = loan.getLoanId();

                                EODRecordModel eodRecord = new EODRecordModel();
                                eodRecord.setLoanId(CurrentLoanId);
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

                                return;
                        }

                        try {
                                processRepayment(loan, accessToken, eodLogDataDtoTemplates, executorIsLast);

                                EODRecordModel eodRecord = new EODRecordModel();
                                eodRecord.setLoanId(CurrentLoanId);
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

                        } catch (Exception e) {
                                EodStatus = "FAILED";
                                EodMessage = "EodActivitiesService | Error porcessing repayment for loan ID ["
                                                + loan.getLoanId()
                                                + "] ";
                                EodDumoData = e.getMessage();
                                CurrentLoanId = loan.getLoanId();

                                log.error("EodActivitiesService | Error processing repayment for loan ID ["
                                                + loan.getLoanId() + "]",
                                                e);

                                EODRecordModel eodRecord = new EODRecordModel();
                                eodRecord.setLoanId(CurrentLoanId);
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
                                return;
                        }

                        count++;
                };

        }

        private Map<String, EODLogDataDto> initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto,
                        int totalCount) {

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

                Map<String, EODLogDataDto> eodLogDataDtoTemplates = EOD_ACTIVITY_NAMES.stream()
                                .collect(Collectors.toMap(Function.identity(), eodActivityName -> {

                                        EODLogDataDto eodLogDataDtoClone = SerializationUtils
                                                        .clone(eodLogDataDtoTemplate);
                                        eodLogDataDtoClone.setActivityId(UUID.randomUUID().toString());
                                        eodLogDataDtoClone.setActivityName(eodActivityName);

                                        return eodLogDataDtoClone;
                                }));

                // Log EOD session start
                EOD_ACTIVITY_NAMES.forEach(eodActivityName -> {
                        EODLogDataDto eodLogDataDto = SerializationUtils
                                        .clone(eodLogDataDtoTemplates.get(eodActivityName));

                        eodLogDataDto.setActivityStatus("Initiated");
                        eodLogDataDto.setActivityName(eodActivityName);
                        eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", eodActivityName));
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        logEODActivity(eodLogDataDto);

                });

                return eodLogDataDtoTemplates;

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

        private void processRepayment(LoanModel loan, String accessToken,
                        Map<String, EODLogDataDto> eodLogDataDtoTemplates, Boolean executorIsLast) {

                log.info("EodActivitiesService | Processing repayment for loan ID [{}]", loan.getLoanId());

                List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                                .findByLoanId(loan.getLoanId());

                EodStatus = "SUCCESS";
                EodMessage = "EodActivitiesService | EOD run successfully for loan ID [" + loan.getLoanId() + "]";
                EodDumoData = null;
                CurrentLoanId = loan.getLoanId();

                // update loan performance
                loanPerformance(loan);

                loanRepaymentSchedule.forEach(schedule -> {
                        boolean isDue = schedule.getDueDate().isBefore(LocalDateTime.now())
                                        || schedule.getDueDate().isEqual(LocalDateTime.now());
                        // log.info("EodActivitiesService | check for filtering [{}] ", isDue);

                        if (!isDue) {
                                return;
                        }

                        Double amountPayable = Double.NaN;

                        try {
                                if (schedule.getPaymentStatus() != LoanRepaymentStatus.PAID) {

                                        ResponseEntity<AccountRetrieverResponseDto> accountdetails = accountRetrieverClient
                                                        .fetchAccountDetails(loan.getRepaymentAcct(),
                                                                        CommonUtil.prependBearerToAccessToken(
                                                                                        accessToken));

                                        amountPayable = accountdetails.getBody().getValue().getClearedBalance()
                                                        - accountdetails.getBody().getValue().getMinBalance();

                                        if (amountPayable == null
                                                        || amountPayable <= 0.0) {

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

                                                return;
                                        } else {

                                                amountPayable = accountdetails.getBody().getValue().getClearedBalance()
                                                                - accountdetails.getBody().getValue().getMinBalance();

                                                Double totalOwed = schedule.getTotalAmount();
                                                Double totalInterestOwed = schedule.getInterest();
                                                Double totalPrincipalOwed = schedule.getPrincipal();

                                                Double totalChargesOwed = 0.00;
                                                Double totalPenalty = 0.00;
                                                Double totalTaxesOwed = 0.00;
                                                Double totalTaxAppliedToChargesOnInterestRepayment = 0.00;
                                                Double totalTaxAppliedToChargesOnInterestPrincipal = 0.00;
                                                Map<String, Double> postedTaxChargeResultMap = new HashMap<>();

                                                ProductResponseDto productResponseDto = productDetails
                                                                .retrieveProductDetails(loan.getProductId());

                                                List<CustomerJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                                                List<CustomerJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                                                if (LoanRepaymentStatus.DUE == schedule.getPaymentStatus()) {
                                                        // charges and taxes on interest repayments
                                                        Double totalChargeAmountOnInterestRepayment = 0.00;
                                                        Double totalTaxAmountOnInterestRepayment = 0.00;
                                                        if (totalInterestOwed > 0) {
                                                                totalChargeAmountOnInterestRepayment = loanDisbursementService
                                                                                .getTotalChargesAmountPerAccountEvent(
                                                                                                productResponseDto,
                                                                                                INTEREST_REPAYMENT,
                                                                                                totalInterestOwed,
                                                                                                accessToken);
                                                                totalTaxAppliedToChargesOnInterestRepayment = loanDisbursementService
                                                                                .getTotalTaxAppliedToChargesPerAccountEvent(
                                                                                                productResponseDto,
                                                                                                INTEREST_REPAYMENT,
                                                                                                totalInterestOwed,
                                                                                                accessToken);
                                                                totalTaxAmountOnInterestRepayment = loanDisbursementService
                                                                                .getTotalTaxAmountPerAccountEvent(
                                                                                                productResponseDto,
                                                                                                INTEREST_REPAYMENT,
                                                                                                totalInterestOwed,
                                                                                                accessToken);
                                                        }
                                                        // charges and taxes on principal repayments
                                                        Double totalChargeAmountOnInterestPrincipal = 0.00;
                                                        Double totalTaxAmountOnInterestPrincipal = 0.00;
                                                        if (totalPrincipalOwed > 0) {
                                                                totalChargeAmountOnInterestPrincipal = loanDisbursementService
                                                                                .getTotalChargesAmountPerAccountEvent(
                                                                                                productResponseDto,
                                                                                                PRINCIPAL_REPAYMENT,
                                                                                                totalPrincipalOwed,
                                                                                                accessToken);
                                                                totalTaxAppliedToChargesOnInterestPrincipal = loanDisbursementService
                                                                                .getTotalTaxAppliedToChargesPerAccountEvent(
                                                                                                productResponseDto,
                                                                                                PRINCIPAL_REPAYMENT,
                                                                                                totalPrincipalOwed,
                                                                                                accessToken);
                                                                totalTaxAmountOnInterestPrincipal = loanDisbursementService
                                                                                .getTotalTaxAmountPerAccountEvent(
                                                                                                productResponseDto,
                                                                                                PRINCIPAL_REPAYMENT,
                                                                                                totalPrincipalOwed,
                                                                                                accessToken);
                                                        }
                                                        totalTaxesOwed = totalTaxAppliedToChargesOnInterestRepayment
                                                                        + totalTaxAmountOnInterestRepayment
                                                                        + totalTaxAppliedToChargesOnInterestPrincipal
                                                                        + totalTaxAmountOnInterestPrincipal;
                                                        totalChargesOwed = totalChargeAmountOnInterestRepayment
                                                                        + totalChargeAmountOnInterestPrincipal;

                                                        schedule.setFees(totalChargesOwed);
                                                        schedule.setTaxes(totalTaxesOwed);
                                                        schedule = loanRepaymentScheduleRepository.save(schedule);
                                                }

                                                if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                                                        totalOwed = schedule.getTotalAmount()
                                                                        - schedule.getTotalAmountPaid();
                                                        totalInterestOwed = schedule.getInterest()
                                                                        - schedule.getInterestPaid();
                                                        totalPrincipalOwed = schedule.getPrincipal()
                                                                        - schedule.getPrincipalPaid();
                                                        totalChargesOwed = schedule.getFees() - schedule.getFeesPaid();
                                                        totalTaxesOwed = schedule.getTaxes() - schedule.getTaxesPaid();
                                                }

                                                if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {
                                                        totalPenalty = schedule.getPenalty()
                                                                        - schedule.getPenaltyPaid();
                                                }

                                                log.info("EodActivitiesService | Loan ID [{}] | Interest [{}] | Principal [{}]",
                                                                loan.getLoanId(), totalInterestOwed,
                                                                totalPrincipalOwed);

                                                if (totalPenalty > 0) {
                                                        totalOwed = totalOwed + totalPenalty;
                                                }

                                                Double totalOwedChargesAndTaxes = totalChargesOwed + totalTaxesOwed;

                                                if (totalOwedChargesAndTaxes > 0
                                                                && totalOwedChargesAndTaxes < amountPayable) {
                                                        amountPayable = amountPayable - totalOwedChargesAndTaxes;
                                                        try {
                                                                if (totalInterestOwed > 0) {
                                                                        postInterestOrPrincipalRepaymentTaxToJournal(
                                                                                        postedTaxChargeResultMap, loan,
                                                                                        totalInterestOwed,
                                                                                        INTEREST_REPAYMENT,
                                                                                        schedule, productResponseDto,
                                                                                        accessToken);
                                                                        postInterestOrPrincipalChargesToJournal(
                                                                                        postedTaxChargeResultMap, loan,
                                                                                        productResponseDto,
                                                                                        totalInterestOwed,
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

                                                                if (totalPrincipalOwed > 0) {
                                                                        postInterestOrPrincipalRepaymentTaxToJournal(
                                                                                        postedTaxChargeResultMap, loan,
                                                                                        totalPrincipalOwed,
                                                                                        PRINCIPAL_REPAYMENT,
                                                                                        schedule, productResponseDto,
                                                                                        accessToken);
                                                                        postInterestOrPrincipalChargesToJournal(
                                                                                        postedTaxChargeResultMap, loan,
                                                                                        productResponseDto,
                                                                                        totalPrincipalOwed,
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

                                                if (totalOwed < amountPayable) {

                                                        try {
                                                                postInterestPaymentJournal(loan, totalInterestOwed,
                                                                                accessToken);
                                                                postPrincialPaymentJournal(loan, totalPrincipalOwed,
                                                                                accessToken);

                                                                if (totalPenalty > 0) {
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

                                                        if (amountPayable > totalInterestOwed) {
                                                                amountPayable = amountPayable - totalInterestOwed;

                                                                try {
                                                                        postInterestPaymentJournal(loan,
                                                                                        totalInterestOwed,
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
                                                                        schedule.setPrincipalPaid(0.0);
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
                        } catch (Exception ex) {
                                throw ex;
                        } finally {
                                EODLogDataDto eodLogDataDto = SerializationUtils
                                                .clone(eodLogDataDtoTemplates.get(EOD_LOAN_REPAYMENTS));

                                if (StringUtils.isNotEmpty(principalRepaymentStatus)
                                                && principalRepaymentStatus.contains("SUCCESS")) {
                                        eodLogDataDto.setActivityStatus("Successful");
                                        eodLogDataDto.setTotalSuccessful(1);
                                } else {
                                        eodLogDataDto.setActivityStatus("Failed");
                                        eodLogDataDto.setTotalFailed(1);
                                }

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
                        }
                });

        }

        ///////////////////////////////////////////////////////////////////////////////////////////////////

        public Map<String, Double> postInterestOrPrincipalChargesToJournal(Map<String, Double> postedTaxChargeResultMap,
                        final LoanModel loan, final ProductResponseDto productResponseDto, Double amount,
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
                                                        Double totalPayableCharge = loanDisbursementService
                                                                        .calculateTotalPayableChargesOnLoan(
                                                                                        chargeResponseBodyDto.getData()
                                                                                                        .getCharge_value(),
                                                                                        BigDecimal.valueOf(amount));

                                                        postedTaxChargeResultMap.put(POSTED_CHARGE_AMOUNT,
                                                                        postedTaxChargeResultMap.getOrDefault(
                                                                                        POSTED_CHARGE_AMOUNT, 0.00)
                                                                                        + totalPayableCharge);

                                                        // If charge is > 0 then create a journal for the charge
                                                        String revenueLedger = findAccountLedgerByLedgerType(
                                                                        chargeResponseBodyDto.getData()
                                                                                        .getCharge_impacted_ledgers(),
                                                                        LedgerTypeEnum.Revenue).getLedger_code();
                                                        if (totalPayableCharge > 0) {
                                                                String currency = chargeResponseBodyDto.getData()
                                                                                .getCurrency();
                                                                CustomerJournalDto.CreditEntries chargeCreditEntry = CustomerJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(totalPayableCharge)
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
                                                                                .debitAmount(totalPayableCharge)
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
                                                                                        Double totalPayableTax = loanDisbursementService
                                                                                                        .calculateTotalPayableTaxChargeOnLoan(
                                                                                                                        taxResponseBodyDto
                                                                                                                                        .getData()
                                                                                                                                        .getTax_values(),
                                                                                                                        BigDecimal.valueOf(
                                                                                                                                        totalPayableCharge));
                                                                                        postedTaxChargeResultMap.put(
                                                                                                        POSTED_TAX_AMOUNT,
                                                                                                        postedTaxChargeResultMap
                                                                                                                        .getOrDefault(POSTED_TAX_AMOUNT,
                                                                                                                                        0.00)
                                                                                                                        + totalPayableTax);

                                                                                        if (totalPayableTax
                                                                                                        .intValue() > 0) {
                                                                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries
                                                                                                                .builder()
                                                                                                                .creditAmount(totalPayableTax)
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
                                                                                                                .debitAmount(totalPayableTax)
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

        public Map<String, Double> postInterestOrPrincipalRepaymentTaxToJournal(
                        Map<String, Double> postedTaxChargeResultMap, LoanModel loan, final Double amount,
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
                                                        Double taxAmt = loanDisbursementService
                                                                        .calculateTotalPayableTaxChargeOnLoan(
                                                                                        taxResponseBodyDto.getData()
                                                                                                        .getTax_values(),
                                                                                        BigDecimal.valueOf(amount));
                                                        postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT,
                                                                        postedTaxChargeResultMap.getOrDefault(
                                                                                        POSTED_TAX_AMOUNT, 0.00)
                                                                                        + taxAmt);

                                                        // If totalPayableTax is > 0 then create a journal
                                                        if (taxAmt.intValue() > 0) {
                                                                String currency = taxResponseBodyDto.getData()
                                                                                .getCurrency();
                                                                CustomerJournalDto.CreditEntries taxCreditEntry = CustomerJournalDto.CreditEntries
                                                                                .builder()
                                                                                .creditAmount(taxAmt)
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
                                                                                .debitAmount(taxAmt.doubleValue())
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

        private void postInterestPaymentJournal(LoanModel loan, Double amountPaid, String accessToken) {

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
                                                        .creditAmount(amountPaid)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Interest Payment | Loan ID [" + loan.getLoanId() + "]")
                                        .debitAmount(amountPaid)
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

        private void postPenaltyAccuralJournal(LoanModel loan, Double penalty, String accessToken,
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
                                                        .debitAmount(penalty)
                                                        .build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder()
                                                        .creditAccountNumber(ledger.getAccountNumber())
                                                        .creditNarration("Penalty Accrual | Loan ID ["
                                                                        + loan.getLoanId() + "]")
                                                        .creditAmount(penalty)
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

        private void postPenaltyPaymentJournal(LoanModel loan, Double penalty, String accessToken) {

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
                                                        .creditAmount(penalty)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }
                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Penalty Repayment | Loan ID [" + loan.getLoanId() + "]")
                                        .debitAmount(penalty)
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

        private void postPrincialPaymentJournal(LoanModel loan, Double amountPaid, String accessToken) {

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
                                                        .creditAmount(amountPaid)
                                                        .build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                        DebitEntries debitEntries = DebitEntries.builder()
                                        .debitAccountNumber(loan.getRepaymentAcct())
                                        .debitNarration("Principal Payment | Loan ID [" + loan.getLoanId() + "]")
                                        .debitAmount(amountPaid)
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
                                                                .debitAmount(schedule.getInterestAccrued())
                                                                .build();

                                                debitEntries.add(debitEntry);
                                        } else {
                                                CreditEntries creditEntry = CreditEntries.builder()
                                                                .creditAccountNumber(ledger.getAccountNumber())
                                                                .creditNarration("Interest Accrued | Loan ID ["
                                                                                + loan.getLoanId() + "]")
                                                                .creditAmount(schedule.getInterest())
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

        public void calculateInterestAccured(LoanModel loan, String accessToken,
                        Map<String, EODLogDataDto> eodLogDataDtoTemplates, Boolean executorIsLast) throws Exception {
                // calculate interest accured for the day

                log.info("EodActivitiesService | calculating Interest accured for loan | Loan ID: {}",
                                loan.getLoanId());
                List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                                .findByLoanIdOrderByDueDateAsc(loan.getLoanId());

                String errorMsg = null;

                int j = 0;
                while (j < loanRepaymentSchedule.size()) {

                        int i = j++; // increment j after assigning to i for use in the loop
                        Double accrueInterest = 0.0;
                        Double currentInterestAccrued = loanRepaymentSchedule.get(i).getInterestAccrued() == null ? 0.0
                                        : loanRepaymentSchedule.get(i).getInterestAccrued();

                        if (loanRepaymentSchedule.get(i).getPaymentStatus() == LoanRepaymentStatus.PAID) {
                                return;
                        }

                        // check if loan need interest accural
                        if (loanRepaymentSchedule.get(i).getInterest() == null
                                        || loanRepaymentSchedule.get(i).getInterest() == 0.0) {
                                return;
                        }

                        // check if interest has been fully accured for the schedule except the last
                        if ((currentInterestAccrued >= loanRepaymentSchedule.get(i)
                                        .getInterest()) && ((i + 1) != loanRepaymentSchedule.size())) {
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
                                                        * loan.getPrincipal().doubleValue();
                                        break;
                                case WEEKLY:
                                        if (isPastDue) {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.DAYS_IN_WEEK)
                                                                * (daysToDueDate + CommonUtil.DAYS_IN_WEEK);
                                        } else {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.DAYS_IN_WEEK)
                                                                * Math.abs(CommonUtil.DAYS_IN_WEEK - daysToDueDate);
                                        }
                                        break;
                                case MONTHLY:
                                        if (isPastDue) {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.DAYS_IN_MONTH)
                                                                * (daysToDueDate + CommonUtil.DAYS_IN_MONTH);
                                        } else {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.DAYS_IN_MONTH)
                                                                * Math.abs(CommonUtil.DAYS_IN_MONTH - daysToDueDate);
                                        }
                                        break;
                                case QUARTERLY:
                                        if (isPastDue) {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.MONTHS_IN_QUARTER)
                                                                * (daysToDueDate + CommonUtil.MONTHS_IN_QUARTER);
                                        } else {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.MONTHS_IN_QUARTER)
                                                                * Math.abs(CommonUtil.MONTHS_IN_QUARTER - daysToDueDate);
                                        }
                                        break;

                                case BI_ANNUALLY:
                                        if (isPastDue) {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.MONTHS_IN_HALF_YEAR)
                                                                * (daysToDueDate + CommonUtil.MONTHS_IN_HALF_YEAR);
                                        } else {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.MONTHS_IN_HALF_YEAR)
                                                                * Math.abs(CommonUtil.MONTHS_IN_HALF_YEAR - daysToDueDate);
                                        }
                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                        * loan.getPrincipal().doubleValue())
                                                        / (CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR))
                                                        * daysToDueDate;

                                                        break;
                                case ANNUALLY:
                                        if (isPastDue) {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.MONTHS_IN_YEAR)
                                                                * (daysToDueDate + CommonUtil.MONTHS_IN_YEAR);
                                        } else {
                                                accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                                * loan.getPrincipal().doubleValue())
                                                                / CommonUtil.MONTHS_IN_YEAR)
                                                                * (CommonUtil.MONTHS_IN_YEAR - daysToDueDate);
                                        }
                                        break;

                                case CUSTOM:
                                        accrueInterest = ((effectiveLoanDetails.getDailyRate()
                                                        * loan.getPrincipal().doubleValue())
                                                        / (loan.getCustomTenor() * CommonUtil.convertCustomTenorToDays(
                                                                        loan.getCustomTenorDuration())))
                                                        * daysToDueDate;

                        }

                        loanRepaymentSchedule.get(i).setInterestAccrued(accrueInterest);
                        loanRepaymentScheduleRepository.save(loanRepaymentSchedule.get(i));

                        if (accrueInterest == 0.0) {
                                log.info(
                                                "EodActivitiesService | Zero interested calculated for loan, journal skipping | Loan ID: {} | Interest [{}]",
                                                loan.getLoanId(), accrueInterest);
                                return;
                        }

                        log.info(
                                        "EodActivitiesService | calculated Interest accured for loan | Loan ID: {} | Interest [{}]",
                                        loan.getLoanId(), accrueInterest);

                        Pair<List<DebitEntries>, List<CreditEntries>> accountingEntries = null;

                        try {
                                accountingEntries = postInterestAccural(loan, accessToken,
                                                accrueInterest - currentInterestAccrued);
                                interestAccuralStatus = "SUCCESS";

                                AccuralRecordModel accuralRecord = new AccuralRecordModel();
                                accuralRecord.setLoanId(loan.getLoanId());
                                accuralRecord.setAmount(accrueInterest - currentInterestAccrued);
                                accuralRecord.setAccuralDate(LocalDateTime.now());
                                accuralRecord.setType("INTEREST ACCRUAL");
                                accuralRecord.setDescription("Interest Accrual for loan ID [" + loan.getLoanId() + "]");

                                accuralRecordRepository.save(accuralRecord);

                                EODLogDataDto eodLogDataDto = SerializationUtils
                                                .clone(eodLogDataDtoTemplates.get(EOD_CUSTOMER_LOAN_ACCURALS));

                                eodLogDataDto.setActivityStatus(interestAccuralStatus);
                                eodLogDataDto.setActivityName(EOD_CUSTOMER_LOAN_ACCURALS);
                                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                assert accountingEntries != null;
                                EODLogObjectDto eodLogObjectDto = EODLogObjectDto.builder()
                                                .calculatedInterest(accrueInterest - currentInterestAccrued)
                                                .accountNumber(loan.getLoanAccount())
                                                .interestAccuralLedgerCode(accountingEntries.getLeft().stream()
                                                                .map(DebitEntries::getDebitAccountNumber)
                                                                .collect(Collectors.joining(", ")))
                                                .interestIncomeLedgerCode(accountingEntries.getRight().stream()
                                                                .map(CreditEntries::getCreditAccountNumber)
                                                                .collect(Collectors.joining(", ")))
                                                .build();

                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                logEODActivity(eodLogDataDto);

                                break;
                        } catch (Exception e) {
                                log.error("Error accruing loans", e);
                                interestAccuralStatus = "FAILED | " + e.getMessage();

                                errorMsg = interestAccuralStatus;

                                throw e;
                        } finally {
                                EODLogDataDto eodLogDataDto = SerializationUtils
                                                .clone(eodLogDataDtoTemplates.get(EOD_CUSTOMER_LOAN_ACCURALS));

                                eodLogDataDto.setActivityName(EOD_CUSTOMER_LOAN_ACCURALS);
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
                                                .calculatedInterest(accrueInterest - currentInterestAccrued)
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

        private Pair<List<DebitEntries>, List<CreditEntries>> postInterestAccural(LoanModel loan, String accessToken,
                        Double interestAccrued) throws Exception {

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
                                                .debitAmount(interestAccrued)
                                                .build();

                                debitEntries.add(debitEntry);
                        } else {
                                CreditEntries creditEntry = CreditEntries.builder()
                                                .creditAccountNumber(ledger.getAccountNumber())
                                                .creditNarration(
                                                                "Interest Accrued | Loan ID [" + loan.getLoanId() + "]")
                                                .creditAmount(interestAccrued)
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

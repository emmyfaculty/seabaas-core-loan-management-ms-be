package com.bazaratech.seabaas.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import com.bazaratech.seabaas.util.LoggerUtil;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
import com.bazaratech.seabaas.client.eod.EndofCycleNotification.EODActivityEndNotificationClient;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.EODAccrualLogObjectDto;
import com.bazaratech.seabaas.dto.request.EODEndNotificationDto;
import com.bazaratech.seabaas.dto.request.EODLogDataDto;
import com.bazaratech.seabaas.dto.request.EODLogDto;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.dto.request.SingleLoanAccuralRequestDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.request.UpdateActivityRunStatusRequestDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.dto.response.SingleLoanAccuralResponseDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.exceptions.LoanAccrualException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.lms.EODAccrualRecordModel;
import com.bazaratech.seabaas.model.lms.EODPenaltyRecordModel;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.lms.EODAccrualRecordRepository;
import com.bazaratech.seabaas.repository.lms.EODPenaltyRecordRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.services.model.AccrualTransactionProcessingResult;
import com.bazaratech.seabaas.services.model.InterestAccrualResult;
import com.bazaratech.seabaas.services.model.PenaltyAccrualResult;
import com.bazaratech.seabaas.util.CommonUtil;
import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStampAt2AM;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Service class responsible for handling the end-of-day (EOD) interest accrual process.
 * <p>
 * This service calculates and accrues interest on customer accounts based on their balances at the end
 * of each business day.
 * </p>
 **/
@Service
public class EODInterestAccrualService {

        //        private static final Logger log = LoggerFactory.getLogger(EODInterestAccrualService.class);
        @Autowired
        private LoggerUtil log;
        public static final double ACCRUAL_FLOOR_THRESHOLD = 0.004;
        private static final long DEFAULT_GRACE_PERIOD_DAYS = 7;

        private static  final String DEFAULT_CURRENCY = "NGN";
        private final String CHANNEL_ID = "EOC_001";
        private final EODAccrualRecordRepository eodAccrualRecordRepository;
        private final LoanRepository loanRepository;
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final ObjectMapper objectMapper;
        private final LoanDisbursementService loanDisbursementService;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;
        private final EODActivityLoggingClient eodActivityLoggingClient;
        private final EODActivityEndNotificationClient eoDActivityEndNotificationClient;
        private final KafkaProducerService kafkaProducer;
        private final EODPenaltyRecordRepository eodPenaltyRecordRepository;

        private final CommonUtil commonUtil;

        int loansForInterestAccrualCount = 0;
        int totalInterestAccrualProcessedCount = 0;
        int totalInterestAccrualSuccessCount = 0;
        int totalInterestAccrualFailedCount = 0;
        int totalInterestAccrualSkippedCount = 0;
        private static  int totalNumberOfDays = 360;

        @Autowired
        @Qualifier("eodAsyncExecutor")
        private AsyncTaskExecutor eodAsyncExecutor;

        public EODInterestAccrualService(EODAccrualRecordRepository eodAccrualRecordRepository, LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, RetrieveProductCreditFactoryDetails productDetails, ObjectMapper objectMapper, LoanDisbursementService loanDisbursementService, AccountRetrieverClient accountRetrieverClient, AccountManagementClient accountManagementClient, EODPenaltyRecordRepository eodPenaltyRecordRepository, EODActivityEndNotificationClient eoDActivityEndNotificationClient, EODActivityLoggingClient eodActivityLoggingClient, KafkaProducerService kafkaProducer, CommonUtil commonUtil) {
                this.eodAccrualRecordRepository = eodAccrualRecordRepository;
                this.loanRepository = loanRepository;
                this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
                this.productDetails = productDetails;
                this.objectMapper = objectMapper;
                this.loanDisbursementService = loanDisbursementService;
                this.accountRetrieverClient = accountRetrieverClient;
                this.accountManagementClient = accountManagementClient;
                this.eodActivityLoggingClient = eodActivityLoggingClient;
                this.eoDActivityEndNotificationClient = eoDActivityEndNotificationClient;
                this.kafkaProducer = kafkaProducer;
                this.eodPenaltyRecordRepository = eodPenaltyRecordRepository;
                this.commonUtil = commonUtil;
        }

//        public void processInterestAccrualForDisbursedLoans(List<LoanModel> disbursedLoans, EODRunTriggerDto eodRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache, Boolean isLast) {
//
//                try {
//
//                        String token = CommonUtil.getCurrentUserToken();
//
//                        loansForInterestAccrualCount = disbursedLoans.size(); // loanRepaymentScheduleRepository.countAllSchedulesForInterestAccrual(eodRunTriggerDto.getCoreBankingDate());
//
//                        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto, loansForInterestAccrualCount, EOD_CUSTOMER_LOAN_ACCRUALS);
//
//                        log.info("EodActivitiesService | LOANS DUE FOR ACCRUAL | COUNT [{}]", disbursedLoans.size());
//
//                        // Create a list to hold all CompletableFutures
//                        List<CompletableFuture<Void>> futures = new ArrayList<>();
//
//                        final int[] count = {0};
//                        final boolean[] executorIsLast = {false};
//
//                        for (LoanModel loan : disbursedLoans) {
//
//                                CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {
//
//                                        // ********* start updates loan schedule classification before accurals
//                                        // *******///
//
//                                        List<LoanRepaymentScheduleModel> loanRepaymentSchedules = loanRepaymentScheduleRepository.findAllUnpaidSchedulesIncludeNotDueAndPartiallyPaidByLoanId(loan.getLoanId());
//
//                                        if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream().anyMatch(schedule -> schedule.getScheduleStartDate() == null)) {
//                                                updateLoanScheduleStartDates(loan, loanRepaymentSchedules);
//                                        }
//
//                                        // close out loans with all paid schedules
//                                        if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream().allMatch(schedule -> LoanRepaymentStatus.PAID.equals(schedule.getPaymentStatus()))) {
//
//                                                commonUtil.closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());
//                                        }
//
//                                        loanRepaymentSchedules.forEach(schedule -> {
//
//                                                if (isLast || (count[0] == loansForInterestAccrualCount - 1 && loansForInterestAccrualCount > 1)) {
//                                                        executorIsLast[0] = true;
//                                                }
//
//                                                try {
//                                                        if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern()) && BulletType.NO_REPAYMENT.equals(loan.getBulletType()) && (schedule.getDueDate().isBefore(eodLogDataDtoTemplate.getCobDate()) || schedule.getDueDate().equals(eodLogDataDtoTemplate.getCobDate())) && (schedule.getPrincipal().add(schedule.getInterest())).compareTo(BigDecimal.ZERO) == 0) {
//
//                                                                schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
//                                                                loanRepaymentScheduleRepository.save(schedule);
//
//                                                                log.info("EodActivitiesService | SCHEDULE SET TO PAID FOR BULLET LOAN | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");
//
//                                                        } else {
//
//                                                                if ((schedule.getDueDate().isBefore(eodLogDataDtoTemplate.getCobDate()) || schedule.getDueDate().equals(eodLogDataDtoTemplate.getCobDate())) && schedule.getGracePeriod().isAfter(eodLogDataDtoTemplate.getCobDate())) {
//
//                                                                        schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
//                                                                        loanRepaymentScheduleRepository.save(schedule);
//
//                                                                        log.info("EodActivitiesService | SCHEDULE SET TO DUE | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");
//
//                                                                } else if (schedule.getGracePeriod().isBefore(eodLogDataDtoTemplate.getCobDate())) {
//
//                                                                        schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
//                                                                        loanRepaymentScheduleRepository.save(schedule);
//
//                                                                        EODLogDataDto penaltyEodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);
//
//
//                                                                        calculatePenalties(loan, schedule, inMemoryProductCache, penaltyEodLogDataDto);
//
//
//                                                                        logEODActivity(penaltyEodLogDataDto, executorIsLast[0]);
//
//                                                                        totalInterestAccrualProcessedCount += 1;
//                                                                        count[0] += 1;
//
//
//                                                                        log.info("EodActivitiesService | SCHEDULE SET TO LATE | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");
//                                                                }
//
//                                                        }
//                                                } catch (Exception ex) {
//                                                        log.error("EodService | Error updating loan schedule status EodService | repayment schedule | {} | {}", schedule.getId(), CommonUtil.getStackTraceAsString(ex, 4));
//                                                }
//
//                                        });
//
//                                        // ********* end updates loan schedule classification before accurals *******///
//                                        EODLogDataDto eodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);
//
//                                        try {
//
//                                                eodLogDataDto = calculateInterestAccrued(loan, loanRepaymentSchedules, executorIsLast[0], eodLogDataDto, token, inMemoryProductCache);
//
//                                                if (EODStatusEnum.Failed.name().equals(eodLogDataDto.getActivityStatus())) {
//                                                        totalInterestAccrualFailedCount += 1;
//                                                } else {
//                                                        totalInterestAccrualSuccessCount += 1;
//                                                }
//
//                                                eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
//                                                eodLogDataDto.setTimeStamp(LocalDateTime.now());
//                                                logEODActivity(eodLogDataDto, executorIsLast[0]);
//
//                                        } catch (Exception e) {
//
//                                                log.error("Error executing EODInterestAccrualService | Error processing accrual for loan %s | {} | {}", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4));
//
//                                                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);
//
//                                                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).reasonForFailure(String.format("Error processing accrual for loan %s | %s", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4))).build();
//                                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
//
//                                                totalInterestAccrualFailedCount += 1;
//
//                                                eodLogDataDto.setTotalFailed(1);
//                                                eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
//                                                eodLogDataDto.setTimeStamp(LocalDateTime.now());
//
//                                                logEODActivity(eodLogDataDto, executorIsLast[0]);
//
//                                        } finally {
//                                                totalInterestAccrualProcessedCount += 1;
//                                                count[0] += 1;
//                                        }
//                                });
//                                futures.add(future);
//                        }
//
//                        // Wait for all futures to complete
//                        CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
//
//                        allOf.join(); // This will block until all futures are complete
//
//                        log.info("executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | all loan accruals have been processed");
//
//                } catch (Exception ex) {
//                        log.error("Error executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | {}", ex.getMessage());
//                }
//
//        }

    public void processInterestAccrualForDisbursedLoans(List<LoanModel> disbursedLoans,
                                                        EODRunTriggerDto eodRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache,
                                                        Boolean isLast) {

        try {

            String token = CommonUtil.getCurrentUserToken();

            loansForInterestAccrualCount = disbursedLoans.size(); // loanRepaymentScheduleRepository.countAllSchedulesForInterestAccrual(eodRunTriggerDto.getCoreBankingDate());

            EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                    loansForInterestAccrualCount, EOD_CUSTOMER_LOAN_ACCRUALS);

            log.info("EodActivitiesService | LOANS DUE FOR ACCRUAL | COUNT [{}]", disbursedLoans.size());

            // Create a list to hold all CompletableFutures
            List<CompletableFuture<Void>> futures = new ArrayList<>();

            final int[] count = { 0 };
            final boolean[] executorIsLast = { false };

            for (LoanModel loan : disbursedLoans) {

                CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {

                    // ********* start updates loan schedule classification before accurals
                    // *******///

                    List<LoanRepaymentScheduleModel> loanRepaymentSchedules = loanRepaymentScheduleRepository
                            .findAllUnpaidSchedulesIncludeNotDueAndPartiallyPaidByLoanId(
                                    loan.getLoanId());

                    if (!loanRepaymentSchedules.isEmpty()
                            && loanRepaymentSchedules.stream().anyMatch(schedule -> schedule
                            .getScheduleStartDate() == null)) {
                        updateLoanScheduleStartDates(loan, loanRepaymentSchedules);
                    }

                    // close out loans with all paid schedules
                    if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream()
                            .allMatch(schedule -> LoanRepaymentStatus.PAID
                                    .equals(schedule.getPaymentStatus()))) {

                        commonUtil.closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());
                    }

                    loanRepaymentSchedules
                            .forEach(schedule -> {

                                if (isLast || (count[0] == loansForInterestAccrualCount - 1
                                        && loansForInterestAccrualCount > 1)) {
                                    executorIsLast[0] = true;
                                }

                                try {
                                    if (LoanRepaymentPattern.BULLET.equals(
                                            loan.getRepaymentPattern())
                                            && BulletType.NO_REPAYMENT
                                            .equals(loan.getBulletType())
                                            &&
                                            (schedule.getDueDate().isBefore(
                                                    eodLogDataDtoTemplate
                                                            .getCobDate())
                                                    ||
                                                    schedule.getDueDate()
                                                            .equals(eodLogDataDtoTemplate
                                                                    .getCobDate()))
                                            &&
                                            (schedule.getPrincipal().add(
                                                    schedule.getInterest()))
                                                    .compareTo(BigDecimal.ZERO) == 0) {

                                        schedule.setPaymentStatus(
                                                LoanRepaymentStatus.PAID);
                                        loanRepaymentScheduleRepository
                                                .save(schedule);

                                        log.info("EodActivitiesService | SCHEDULE SET TO PAID FOR BULLET LOAN | LOAN ID ["
                                                + schedule.getLoanId()
                                                + "]"
                                                + " | SCHEDULE ID ["
                                                + schedule.getId()
                                                + "]");

                                    } else {

                                        if ((schedule.getDueDate().isBefore(
                                                eodLogDataDtoTemplate
                                                        .getCobDate())
                                                || schedule.getDueDate()
                                                .equals(eodLogDataDtoTemplate
                                                        .getCobDate()))
                                                && schedule.getGracePeriod()
                                                .isAfter(eodLogDataDtoTemplate
                                                        .getCobDate())) {

                                            schedule.setPaymentStatus(
                                                    LoanRepaymentStatus.DUE);
                                            loanRepaymentScheduleRepository
                                                    .save(schedule);

                                            log.info("EodActivitiesService | SCHEDULE SET TO DUE | LOAN ID ["
                                                    + schedule.getLoanId()
                                                    + "]"
                                                    + " | SCHEDULE ID ["
                                                    + schedule.getId()
                                                    + "]");

                                        } else if (schedule.getGracePeriod()
                                                .isBefore(eodLogDataDtoTemplate
                                                        .getCobDate())) {

                                            schedule.setPaymentStatus(
                                                    LoanRepaymentStatus.LATE);
                                            loanRepaymentScheduleRepository
                                                    .save(schedule);

                                            EODLogDataDto penaltyEodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);


                                            calculatePenalties(loan,
                                                    schedule,
                                                    inMemoryProductCache,
                                                    penaltyEodLogDataDto);


                                            logEODActivity(penaltyEodLogDataDto, executorIsLast[0]);

                                            totalInterestAccrualProcessedCount += 1;
                                            count[0] += 1;


                                            log.info("EodActivitiesService | SCHEDULE SET TO LATE | LOAN ID ["
                                                    + schedule.getLoanId()
                                                    + "]"
                                                    + " | SCHEDULE ID ["
                                                    + schedule.getId()
                                                    + "]");
                                        }

                                    }
                                } catch (Exception ex) {
                                    log.error("EodService | Error updating loan schedule status EodService | repayment schedule | {} | {}",
                                            schedule.getId(),
                                            CommonUtil.getStackTraceAsString(
                                                    ex, 4));
                                }

                            });

                    // ********* end updates loan schedule classification before accurals *******///
                    EODLogDataDto eodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);

                    try {

                        eodLogDataDto = calculateInterestAccrued(loan, loanRepaymentSchedules,
                                executorIsLast[0],
                                eodLogDataDto, token,
                                inMemoryProductCache);

                        if (EODStatusEnum.Failed.name()
                                .equals(eodLogDataDto.getActivityStatus())) {
                            totalInterestAccrualFailedCount += 1;
                        } else {
                            totalInterestAccrualSuccessCount += 1;
                        }

                        eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                        logEODActivity(eodLogDataDto, executorIsLast[0]);

                    } catch (Exception e) {

                        log.error(
                                "Error executing EODInterestAccrualService | Error processing accrual for loan %s | {} | {}",
                                loan.getLoanAccount(),
                                CommonUtil.getStackTraceAsString(e, 4));

                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto
                                .builder()
                                .loanAccountNumber(loan.getLoanAccount())
                                .loanId(loan.getLoanId().toString())
                                .reasonForFailure(String.format(
                                        "Error processing accrual for loan %s | %s",
                                        loan.getLoanAccount(),
                                        CommonUtil.getStackTraceAsString(e, 4)))
                                .build();
                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                        totalInterestAccrualFailedCount += 1;

                        eodLogDataDto.setTotalFailed(1);
                        eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        logEODActivity(eodLogDataDto, executorIsLast[0]);

                    } finally {
                        totalInterestAccrualProcessedCount += 1;
                        count[0] += 1;
                    }
                });
                futures.add(future);
            }

            // Wait for all futures to complete
            CompletableFuture<Void> allOf = CompletableFuture
                    .allOf(futures.toArray(new CompletableFuture[0]));

            allOf.join(); // This will block until all futures are complete

            log.info("executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | all loan accruals have been processed");

        } catch (Exception ex) {
            log.error("Error executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | {}",
                    ex.getMessage());
        }

    }


        public void processInterestAccrualForDisbursedLoansPerProduct(List<LoanModel> disbursedLoans, EODRunTriggerDto eodRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache, Boolean isLast) {

                try {

                        String token = CommonUtil.getCurrentUserToken();

                        loansForInterestAccrualCount = disbursedLoans.size();

                        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto, loansForInterestAccrualCount, EOD_CUSTOMER_LOAN_ACCRUALS);

                        log.info("EodActivitiesService | LOANS DUE FOR ACCRUAL | COUNT [{}]", disbursedLoans.size());

                        // Create a list to hold all CompletableFutures
                        List<CompletableFuture<Void>> futures = new ArrayList<>();

                        final int[] count = {0};
                        final boolean[] executorIsLast = {false};

                        Map<UUID, List<LoanModel>> disbursedLoansByProduct = disbursedLoans.stream().collect(Collectors.groupingBy(LoanModel::getProductId, Collectors.toList()));

                        for (Map.Entry<UUID, List<LoanModel>> entry : disbursedLoansByProduct.entrySet()) {
                                UUID productId = entry.getKey();

                                List<LoanModel> loansPerProduct = entry.getValue();

                                List<PenaltyAccrualResult> penaltyAccrualResults = new ArrayList<>();
                                List<InterestAccrualResult> interestAccrualResults = new ArrayList<>();

                                for (LoanModel loan : loansPerProduct) {

//                                        CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {

                                                EODLogDataDto eodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);

                                                // ********* start updates loan schedule classification before accruals
                                                // *******///

                                                List<LoanRepaymentScheduleModel> loanRepaymentSchedules = loanRepaymentScheduleRepository.findAllUnpaidSchedulesIncludeNotDueAndPartiallyPaidByLoanId(loan.getLoanId());

                                                if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream().anyMatch(schedule -> schedule.getScheduleStartDate() == null)) {
                                                        updateLoanScheduleStartDates(loan, loanRepaymentSchedules);
                                                }

                                                // close out loans with all paid schedules
                                                if (!loanRepaymentSchedules.isEmpty() && loanRepaymentSchedules.stream().allMatch(schedule -> LoanRepaymentStatus.PAID.equals(schedule.getPaymentStatus()))) {

                                                        commonUtil.closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());
                                                }

                                                loanRepaymentSchedules.forEach(schedule -> {
                                                        if (isLast || (count[0] == loansForInterestAccrualCount - 1 && loansForInterestAccrualCount > 1)) {
                                                                executorIsLast[0] = true;
                                                        }

                                                        EODLogDataDto penaltyEodLogDataDto = null;

                                                        try {
                                                                if (schedule.getGracePeriod() == null) {
                                                                        //If grace period not set (for migration loans) assume a default of 7 days from due date
                                                                        schedule.setGracePeriod(schedule.getDueDate().plusDays(DEFAULT_GRACE_PERIOD_DAYS));
                                                                }

                                                                if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern()) && BulletType.NO_REPAYMENT.equals(loan.getBulletType()) && (schedule.getDueDate().isBefore(eodLogDataDtoTemplate.getCobDate()) || schedule.getDueDate().equals(eodLogDataDtoTemplate.getCobDate())) && (schedule.getPrincipal().add(Optional.ofNullable(schedule.getInterest()).orElse(BigDecimal.ZERO))).compareTo(BigDecimal.ZERO) == 0) {

                                                                        schedule.setPaymentStatus(LoanRepaymentStatus.PAID);
                                                                        loanRepaymentScheduleRepository.save(schedule);

                                                                        log.info("EodActivitiesService | SCHEDULE SET TO PAID FOR BULLET LOAN | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");

                                                                } else {

                                                                        if ((schedule.getDueDate().isBefore(eodLogDataDtoTemplate.getCobDate()) || schedule.getDueDate().equals(eodLogDataDtoTemplate.getCobDate())) && schedule.getGracePeriod().isAfter(eodLogDataDtoTemplate.getCobDate())) {

                                                                                schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
                                                                                loanRepaymentScheduleRepository.save(schedule);

                                                                                log.info("EodActivitiesService | SCHEDULE SET TO DUE | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");

                                                                        } else if (schedule.getGracePeriod().isBefore(eodLogDataDtoTemplate.getCobDate())) {

                                                                                schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
                                                                                loanRepaymentScheduleRepository.save(schedule);

                                                                                penaltyEodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);

                                                                                // Check if penalty accrual for this schedule and date already exists
                                                                                if (!eodPenaltyRecordRepository.existsByRepaymentScheduleIdAndAccrualDate(schedule.getId(), eodLogDataDtoTemplate.getCobDate())) {

//                                                                                        calculatePenalties(loan, schedule, inMemoryProductCache, penaltyEodLogDataDto);
                                                                                        PenaltyAccrualResult penaltyAccrualResult = calculatePenaltiesPerContract(loan, schedule, inMemoryProductCache, penaltyEodLogDataDto, executorIsLast[0]);
                                                                                        if (penaltyAccrualResult != null) {
                                                                                                penaltyAccrualResults.add(penaltyAccrualResult);
                                                                                        }

                                                                                        totalInterestAccrualProcessedCount += 1;
                                                                                        count[0] += 1;

                                                                                        log.info("EodActivitiesService | SCHEDULE SET TO LATE | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");
                                                                                } else {
                                                                                        log.info("Skipping duplicate penalty accrual for schedule {} on date {}", schedule.getId(), eodLogDataDtoTemplate.getCobDate());
                                                                                }
                                                                        }

                                                                }
                                                        } catch (Exception ex) {
                                                                log.error("EodService | Error updating loan schedule status EodService | repayment schedule | {} | {}", schedule.getId(), CommonUtil.getStackTraceAsString(ex, 4));
                                                        }

                                                });

                                                // ********* end updates loan schedule classification before accruals
                                                // *******///

                                                try {


                                                        boolean exists = eodAccrualRecordRepository.existsByLoanIdAndAccrualDate(loan.getLoanId(), eodLogDataDtoTemplate.getCobDate());
                                                        log.info("eodAccrualRecordRepository.existsByLoanIdAndAccrualDate" + String.valueOf(exists));
                                                        // Check if interest accrual for this loan and date already exists
                                                        if (!exists) {
                                                                log.info("eodAccrualRecord=============" + String.valueOf(exists));

                                                                InterestAccrualResult interestAccrualResult = calculateInterestAccruedPerContract(loan, loanRepaymentSchedules, executorIsLast[0], eodLogDataDto, token, inMemoryProductCache);

                                                                if (interestAccrualResult != null && interestAccrualResult.getEodLogDataDto() != null) {
                                                                        if (EODStatusEnum.Failed.name().equals(eodLogDataDto.getActivityStatus())) {
                                                                                totalInterestAccrualFailedCount += 1;
                                                                        } else {
                                                                                totalInterestAccrualSuccessCount += 1;
                                                                        }

                                                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                                                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                                                        interestAccrualResults.add(interestAccrualResult);
                                                                }
                                                        } else {
                                                                log.info("Skipping duplicate interest accrual for loan {} on date {}", loan.getLoanId(), eodLogDataDtoTemplate.getCobDate());
                                                        }

                                                } catch (Exception e) {

                                                        log.error("Error executing EODInterestAccrualService | Error processing accrual for loan %s | {} | {}", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4));

                                                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).reasonForFailure(String.format("Error processing accrual for loan %s | %s", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4))).build();
                                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                                        totalInterestAccrualFailedCount += 1;

                                                        eodLogDataDto.setTotalFailed(1);
                                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                                        logEODActivity(eodLogDataDto, executorIsLast[0]);

                                                } finally {
                                                        totalInterestAccrualProcessedCount += 1;
                                                        count[0] += 1;
                                                }
//                                        });
//                                        futures.add(future);
                                }

                                // Wait for all futures to complete for each product then we can post
                                CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

                                allOf.join(); // This will block until all futures are complete

                                postInterestAccrualForProduct(eodRunTriggerDto, inMemoryProductCache, interestAccrualResults, productId);
                                postPenaltyAccrualForProduct(eodRunTriggerDto, inMemoryProductCache,
                                         penaltyAccrualResults, productId);


                        }

                        log.info("executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | all loan accruals have been processed");

                } catch (Exception ex) {
                        log.error("Error executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | {} | {}", ex.getMessage(), CommonUtil.getStackTraceAsString(ex, 100));
                }

        }


        @NotNull
        private static EODLogDataDto createEODLogDataFromTemplate(EODLogDataDto eodLogDataDtoTemplate) {
                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);
                return eodLogDataDto;
        }

        private void postPenaltyAccrualForProduct(EODRunTriggerDto eodEODRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache, List<PenaltyAccrualResult> penaltyAccrualResults, UUID productId) {

                boolean[] journalPosted = {false};

                try {
                        BigDecimal penaltyAccrualForProduct = penaltyAccrualResults.stream().map(PenaltyAccrualResult::getPenaltyAccrualAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);

                        ProductResponseDto productResponseDto = inMemoryProductCache.get(productId);

                        if (productResponseDto != null && penaltyAccrualForProduct.compareTo(BigDecimal.ZERO) > 0) {

                                JournalResponseStatus response = postPenaltyAccrualJournalForProduct(productResponseDto, penaltyAccrualForProduct, eodEODRunTriggerDto.getCobDate());

                                if (response != null && response.is_posting_success()) {

                                        journalPosted[0] = true;

                                        eodPenaltyRecordRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodPenaltyRecordModel).filter(Objects::nonNull).toList());

                                        loanRepaymentScheduleRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getLoanRepaymentScheduleModel).filter(Objects::nonNull).toList());

                                } else { // Persist failure response
                                        eodPenaltyRecordRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodPenaltyRecordModel).filter(Objects::nonNull).peek(eodPenaltyRecordModel -> eodPenaltyRecordModel.setStatus(EODStatusEnum.Failed)).toList());
                                }
                        }
                } catch (Exception ex) {
                        eodPenaltyRecordRepository.saveAll(penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodPenaltyRecordModel).filter(Objects::nonNull).peek(eodPenaltyRecordModel -> {
                                if (journalPosted[0]) {
                                        eodPenaltyRecordModel.setStatus(EODStatusEnum.Failed);
                                }
                        }).toList());
                } finally {
                        if (penaltyAccrualResults != null) {
                                penaltyAccrualResults.stream().filter(Objects::nonNull).map(PenaltyAccrualResult::getEodLogDataDto).filter(Objects::nonNull).forEach(eodLogDataDto -> {
                                        if (eodLogDataDto != null) {
                                                logEODActivity(eodLogDataDto, eodLogDataDto.isHasActivityRunEnded());
                                        }
                                });
                        }
                }
        }

        private void postInterestAccrualForProduct(EODRunTriggerDto eodRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache, List<InterestAccrualResult> interestAccrualResults, UUID productId) {
                boolean[] journalPosted = {false};

                try {
                        BigDecimal interestAccrualForProduct = interestAccrualResults.stream().filter(result -> result != null && result.getEodAccrualRecordModel() != null && EODStatusEnum.Successful.equals(result.getEodAccrualRecordModel().getStatus())).map(InterestAccrualResult::getInterestAccrualAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
                        System.out.println("interestAccrualResults response: " + objectMapper.writeValueAsString(interestAccrualResults));
                        System.out.println("interestAccrualForProduct response: " + interestAccrualForProduct);

                        ProductResponseDto productResponseDto = inMemoryProductCache.get(productId);


                        System.out.println("productResponseDto response: " + objectMapper.writeValueAsString(productResponseDto));

                        if (productResponseDto != null && interestAccrualForProduct.compareTo(BigDecimal.ZERO) > 0) {

                                AccrualTransactionProcessingResult response = postInterestAccrualJournalPerProduct(interestAccrualForProduct, productResponseDto, eodRunTriggerDto.getCobDate());

                                System.out.println("AccrualTransactionProcessingResult response: " + objectMapper.writeValueAsString(response));

                                if (response.getJournalResponseStatus() != null && response.getJournalResponseStatus().is_posting_success()) {

                                        journalPosted[0] = true;

                                        loanRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getLoan).filter(Objects::nonNull).toList());

                                        eodAccrualRecordRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodAccrualRecordModel).filter(Objects::nonNull).toList());


                                        loanRepaymentScheduleRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getLoanRepaymentScheduleModel).filter(Objects::nonNull).toList());

                                } else {
                                        System.out.println("==================running else================");

                                        // Persist failure response
                                        eodAccrualRecordRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodAccrualRecordModel).filter(Objects::nonNull).peek(eodAccrualRecordModel -> {
                                                if (!journalPosted[0]) {
                                                        eodAccrualRecordModel.setStatus(EODStatusEnum.Failed);
                                                }
                                                eodAccrualRecordModel.setDescription(eodAccrualRecordModel.getDescription() + " " + response.getJournalResponseStatus());
                                        }).toList());

                                }
                        }

                } catch (Exception ex) {

                        System.out.println("==================================" + ex.getMessage());
                        eodAccrualRecordRepository.saveAll(interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodAccrualRecordModel).filter(Objects::nonNull).peek(eodAccrualRecordModel -> {
                                if (!journalPosted[0]) {
                                        eodAccrualRecordModel.setStatus(EODStatusEnum.Failed);
                                }
                                eodAccrualRecordModel.setDescription(eodAccrualRecordModel.getDescription() + " " + CommonUtil.getStackTraceAsString(ex, 100));
                        }).toList());
                } finally {
                        System.out.println("==================running finally================");

                        if (interestAccrualResults != null) {
                                interestAccrualResults.stream().filter(Objects::nonNull).map(InterestAccrualResult::getEodLogDataDto).filter(Objects::nonNull).forEach(eodLogDataDto -> {
                                        if (eodLogDataDto != null) {
                                                logEODActivity(eodLogDataDto, eodLogDataDto.isHasActivityRunEnded());
                                        }
                                });
                        }
                }

        }

//        public EODLogDataDto calculateInterestAccrued(LoanModel loan, List<LoanRepaymentScheduleModel> schedulesForLoan,
//                                                      Boolean executorIsLast, EODLogDataDto eodLogDataDto,
//                                                      String accessToken, Map<UUID,
//                        ProductResponseDto> inMemoryProductCache) {
//
//                StringBuilder eodMessage = new StringBuilder();
//                String eodStatus = null;
//                BigDecimal totalInterestAccrued = BigDecimal.ZERO;
//                AccrualTransactionProcessingResult txnJournalProcessingResult = null;
//                ProductResponseDto productResponseDto = null;
//
//                try {
//
//                        // calculate interest accured for the day
//                        log.info("EodActivitiesService | calculating Interest accrued for loan | Loan ID: {}", loan.getLoanId());
//
//                        EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId()).stream().findFirst().orElse(null);
//
//                        /*
//                         * Start accruals based on the following
//                         * - Last successful EOD run date
//                         * - Last successful accrual date
//                         * - If not available use the loan disbursement
//                         */
//                        LocalDate accrualStartDate = accrualRecordModel != null ? accrualRecordModel.getAccrualDate() : loan.getLastEodDate() != null ? loan.getLastEodDate() : loan.getDisburseDate().toLocalDateTime().toLocalDate();
//
//                        // We should trigger from core-banking start date
//                        LocalDate accrualDate = eodLogDataDto.getCobDate();
//
//                        // If the accrual start date passed in is in the past... return
//                        Long daysToAccrue = Math.max(ChronoUnit.DAYS.between(accrualStartDate, accrualDate), 1);
//
//                        /*
//                         * EOD accrual already successfully processed no need to run again...
//                         * If the accrual start date passed in is in the past... return
//                         */
//                        if ((accrualDate.isBefore(accrualStartDate) || accrualDate.equals(accrualStartDate))) {
//                                return skipEODAccrualAlreadySuccessful(loan, eodLogDataDto, eodMessage);
//                        }
//
//                        // Get all repayment schedules due for accrual - We should only accrue on not
//                        // due repayment schedules
//                        // List<LoanRepaymentScheduleModel> loanRepaymentSchedules =
//                        // loanRepaymentScheduleRepository
//                        // .findByLoanIdAndScheduleStartDateAndPaymentStatus(loan.getLoanId(),
//                        // eodLogDataDto.getCoreBankingDate(), LoanRepaymentStatus.NOT_DUE);
//
//                        List<LoanRepaymentScheduleModel> loanSchedulesForAccrual = schedulesForLoan.stream().filter(schedule -> (schedule.getScheduleStartDate().isBefore(eodLogDataDto.getCobDate()) && schedule.getDueDate().isAfter(eodLogDataDto.getCobDate()) || schedule.getDueDate().isEqual(eodLogDataDto.getCobDate())) || LoanRepaymentStatus.NOT_DUE.equals(schedule.getPaymentStatus())).toList();
//
//                        // LoanRepaymentScheduleModel lastSchedule =
//                        // loanRepaymentScheduleRepository.findLastRepaymentSchedule(loan.getLoanId());
//
//                        LoanRepaymentScheduleModel lastSchedule = !schedulesForLoan.isEmpty() ? schedulesForLoan.get(schedulesForLoan.size() - 1) : null;
//
//                        // Map<Long, LoanRepaymentScheduleModel> repaymentSchedulesForAccrual = new
//                        // HashMap<>();
//                        boolean accrueOnLastScheule = false;
//
//                        if (lastSchedule == null) {
//
//                                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
//                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
//                                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Unable to process interest accrual | No repayment schedule found for Loan id %s", loan.getLoanAccount()));
//                                eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
//                                eodLogDataDto.setTotalFailed(1);
//
//                                log.info("EodActivitiesService | failed : {} | Loan repayment schedule not found", loan.getLoanAccount());
//
//                        } else {
//                                // check if loan is a bullet repayment type
//                                if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern())) {
//                                        switch (loan.getBulletType()) {
//                                                case PRINCIPAL_REPAYMENT:
//                                                        accrueOnLastScheule = false;
//                                                        break;
//                                                case INTEREST_REPAYMENT:
//                                                        accrueOnLastScheule = true;
//                                                        break;
//                                                case NO_REPAYMENT:
//                                                        accrueOnLastScheule = true;
//                                                        break;
//                                        }
//
//                                }
//
//                        }
//
//                        if (accrueOnLastScheule) {
//                                loanSchedulesForAccrual = loanSchedulesForAccrual.stream().filter(schedule -> schedule.getId().equals(lastSchedule.getId())).toList();
//                        }
//
//                        // Let's send log activity even for mature loans where no additional accrual is
//                        // required.
//                        if (loanSchedulesForAccrual.isEmpty()) {
//                                return null;
//                                //We don't have to explicitly log this just log penalty instead
//                                //return skipEODAccrualForMatureLoans(loan, eodLogDataDto, eodMessage);
//
//                        }
//
//                        for (LoanRepaymentScheduleModel scheduleForAccrual : loanSchedulesForAccrual) {
//
//                                // check how many days between the last successful accrual and the current date
//                                // are covered in the gap between the schedule start date and the due date
//                                LocalDate maxStart = accrualStartDate.isAfter(scheduleForAccrual.getScheduleStartDate()) ? accrualStartDate : scheduleForAccrual.getScheduleStartDate();
//                                LocalDate minEnd = accrualDate.isBefore(scheduleForAccrual.getDueDate()) ? accrualDate : scheduleForAccrual.getDueDate();
//
//                                if (maxStart.isAfter(minEnd)) {
//                                        return skipEODAccrualAlreadySuccessful(loan, eodLogDataDto, eodMessage);
//                                } else {
//                                        daysToAccrue = Math.max(ChronoUnit.DAYS.between(maxStart, minEnd), 1);
//                                }
//
//                                int scheduleDays = Math.toIntExact(ChronoUnit.DAYS.between(scheduleForAccrual.getScheduleStartDate(), scheduleForAccrual.getDueDate()));
//
//                                // Calculate interest accrued for the day
//                                BigDecimal singleDayInterest = scheduleForAccrual.getInterest().divide(BigDecimal.valueOf(scheduleDays), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_DOWN);
//
//                                // get loan product accounting entry detail - let's cache this for efficiency
//                                // shouldn't have to fetch for every call
//                                if (inMemoryProductCache.containsKey(loan.getProductId())) {
//                                        productResponseDto = inMemoryProductCache.get(loan.getProductId());
//                                } else {
//                                        productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());
//                                        inMemoryProductCache.put(loan.getProductId(), productResponseDto);
//                                }
//
//                                try {
//                                        // If interest accrued is greater than Zero, post the journal and update the
//                                        // loan repayment schedule
//                                        totalInterestAccrued = CommonUtil.roundBigDecimalAmount(singleDayInterest.multiply(BigDecimal.valueOf(daysToAccrue)));
//
//                                        BigDecimal finalAccruedInterest = totalInterestAccrued;
//                                        BigDecimal currentAccruedInterest = scheduleForAccrual.getInterestAccrued() != null ? scheduleForAccrual.getInterestAccrued() : BigDecimal.ZERO;
//
//                                        if ((totalInterestAccrued.add(currentAccruedInterest)).compareTo(scheduleForAccrual.getInterest()) >= 0) {
//
//                                                finalAccruedInterest = scheduleForAccrual.getInterest().subtract(currentAccruedInterest);
//                                        }
//
//                                        if (finalAccruedInterest.compareTo(BigDecimal.valueOf(ACCRUAL_FLOOR_THRESHOLD)) > 0) {
//                                                txnJournalProcessingResult = postInterestAccrual(loan, finalAccruedInterest, productResponseDto, eodLogDataDto.getCobDate());
//
//                                                scheduleForAccrual.setInterestAccrued(scheduleForAccrual.getInterestAccrued() != null ? scheduleForAccrual.getInterestAccrued().add(finalAccruedInterest) : finalAccruedInterest);
//
//                                                loanRepaymentScheduleRepository.save(scheduleForAccrual);
//                                        }
//
//                                        String successMessageLog = String.format("Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f  | Interest Accrued posted: %.2f | Days to Accrue: %s | Principal Amount: %.2f |  Interest rate %.6f | repayment schedule %s", loan.getLoanAccount(), totalInterestAccrued, finalAccruedInterest, daysToAccrue, loan.getPrincipal(), loan.getInterestRate(), scheduleForAccrual.getId());
//
//                                        EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
//                                        eodAccrualRecord.setLoanId(loan.getLoanId());
//                                        eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
//                                        eodAccrualRecord.setAccrualDate(accrualDate);
//                                        eodAccrualRecord.setAmount(totalInterestAccrued);
//                                        eodAccrualRecord.setStatus(EODStatusEnum.Successful);
//                                        eodAccrualRecord.setDescription(successMessageLog);
//                                        eodAccrualRecordRepository.save(eodAccrualRecord);
//
//                                        eodLogDataDto.setActivityStatus(eodStatus);
//                                        eodLogDataDto.setLogMessage(eodMessage.append("\n").append(successMessageLog).toString());
//                                        eodLogDataDto.setTotalSuccessful(1);
//                                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(totalInterestAccrued).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).interestAccrualLedgerCode(txnJournalProcessingResult != null ? txnJournalProcessingResult.getDebitEntries().stream().map(DebitEntries::getDebitAccountNumber).collect(Collectors.joining(", ")) : "").repaymentScheduleId(scheduleForAccrual.getId().toString()).build();
//                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
//
//                                        //logEODActivity(eodLogDataDto, executorIsLast);
//
//                                        // Capture last successful accrual run date
//                                        loan.setLastEodDate(accrualDate);
//                                        loanRepository.save(loan);
//
//                                } catch (Exception e) {
//                                        log.error("Error accruing loans", e);
//                                        log.error("EodActivitiesService | Error processsing interest accrual for loan ID [" + loan.getLoanId() + "]", e);
//
//                                        EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
//                                        eodAccrualRecord.setLoanId(loan.getLoanId());
//                                        if (scheduleForAccrual != null) {
//                                                eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
//                                        }
//                                        eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
//                                        eodAccrualRecord.setAmount(totalInterestAccrued);
//                                        eodAccrualRecord.setStatus(EODStatusEnum.Failed);
//                                        eodAccrualRecord.setDescription("Failed to accrue interest for loan ID [" + loan.getLoanId() + "]" + CommonUtil.getStackTraceAsString(e, 4));
//                                        eodAccrualRecordRepository.save(eodAccrualRecord);
//
//                                        eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
//                                        eodLogDataDto.setLogMessage(eodMessage.append(String.format("EodActivitiesService | accrual processing failed | interest %.2f, on due repayment :%s on loan :%s on loan product :%s", totalInterestAccrued, scheduleForAccrual != null ? scheduleForAccrual.getId() : "", loan.getLoanAccount(), productResponseDto != null ? productResponseDto.getResponseData().getName() : "")).toString());
//                                        eodLogDataDto.setTotalFailed(1);
//
//                                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(totalInterestAccrued).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).interestAccrualLedgerCode(txnJournalProcessingResult != null ? txnJournalProcessingResult.getDebitEntries().stream().map(DebitEntries::getDebitAccountNumber).collect(Collectors.joining(", ")) : "").reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanAccount() + "]" + " On loan product: " + CommonUtil.getStackTraceAsString(e, 4)).build();
//
//                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
//
//                                }
//
//                        }
//
//                } catch (Exception e) {
//                        log.error("Error accruing loans", e);
//
//                        log.error("EodActivitiesService | Error processsing interest accrual for loan ID [" + loan.getLoanId() + "]", e);
//
//                        EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
//                        eodAccrualRecord.setLoanId(loan.getLoanId());
//                        eodAccrualRecord.setRepaymentScheduleId(null);
//                        eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
//                        eodAccrualRecord.setAmount(totalInterestAccrued);
//                        eodAccrualRecord.setStatus(EODStatusEnum.Failed);
//                        eodAccrualRecord.setDescription("Failed to accrue interest for loan ID [" + loan.getLoanId() + "]" + CommonUtil.getStackTraceAsString(e, 4));
//                        eodAccrualRecordRepository.save(eodAccrualRecord);
//
//                        eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
//                        eodLogDataDto.setLogMessage(eodMessage.append(String.format("EodActivitiesService | accrual processing failed") + CommonUtil.getStackTraceAsString(e, 4)).toString());
//                        eodLogDataDto.setTotalFailed(1);
//
//                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(totalInterestAccrued).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).interestAccrualLedgerCode(txnJournalProcessingResult != null ? txnJournalProcessingResult.getDebitEntries().stream().map(DebitEntries::getDebitAccountNumber).collect(Collectors.joining(", ")) : "").reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanAccount() + "]" + " On loan product: " + CommonUtil.getStackTraceAsString(e, 4)).build();
//
//                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
//
//                        eodLogDataDto.setHasActivityRunEnded(executorIsLast);
//                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
//
//                        loanRepository.save(loan);
//
//                }
//
//                return eodLogDataDto;
//
//        }

    public EODLogDataDto calculateInterestAccrued(LoanModel loan, List<LoanRepaymentScheduleModel> schedulesForLoan,
                                                  Boolean executorIsLast,
                                                  EODLogDataDto eodLogDataDto,
                                                  String accessToken, Map<UUID, ProductResponseDto> inMemoryProductCache) {

        StringBuilder eodMessage = new StringBuilder();
        String eodStatus = null;
        BigDecimal totalInterestAccrued = BigDecimal.ZERO;
        AccrualTransactionProcessingResult txnJournalProcessingResult = null;
        ProductResponseDto productResponseDto = null;

        try {

            // calculate interest accured for the day
            log.info("EodActivitiesService | calculating Interest accrued for loan | Loan ID: {}",
                    loan.getLoanId());

            EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository
                    .findLastSuccessfulEODAccrual(loan.getLoanId())
                    .stream().findFirst().orElse(null);

            /*
             * Start accruals based on the following
             * - Last successful EOD run date
             * - Last successful accrual date
             * - If not available use the loan disbursement
             */
            LocalDate accrualStartDate = accrualRecordModel != null ? accrualRecordModel.getAccrualDate()
                    : loan.getLastEodDate() != null ? loan.getLastEodDate()
                    : loan.getDisburseDate().toLocalDateTime().toLocalDate();

            // We should trigger from core-banking start date
            LocalDate accrualDate = eodLogDataDto.getCobDate();

            // If the accrual start date passed in is in the past... return
            Long daysToAccrue = Math.max(ChronoUnit.DAYS.between(accrualStartDate,
                    accrualDate), 1);

            /*
             * EOD accrual already successfully processed no need to run again...
             * If the accrual start date passed in is in the past... return
             */
            if ((accrualDate.isBefore(accrualStartDate) || accrualDate.equals(accrualStartDate))) {
                return skipEODAccrualAlreadySuccessful(loan, eodLogDataDto, eodMessage);
            }

            // Get all repayment schedules due for accrual - We should only accrue on not
            // due repayment schedules
            // List<LoanRepaymentScheduleModel> loanRepaymentSchedules =
            // loanRepaymentScheduleRepository
            // .findByLoanIdAndScheduleStartDateAndPaymentStatus(loan.getLoanId(),
            // eodLogDataDto.getCoreBankingDate(), LoanRepaymentStatus.NOT_DUE);

            List<LoanRepaymentScheduleModel> loanSchedulesForAccrual = schedulesForLoan.stream()
                    .filter(schedule -> (schedule.getScheduleStartDate()
                            .isBefore(eodLogDataDto.getCobDate()) &&
                            schedule.getDueDate()
                                    .isAfter(eodLogDataDto.getCobDate())
                            || schedule.getDueDate()
                            .isEqual(eodLogDataDto.getCobDate()))
                            || LoanRepaymentStatus.NOT_DUE
                            .equals(schedule.getPaymentStatus()))
                    .toList();

            // LoanRepaymentScheduleModel lastSchedule =
            // loanRepaymentScheduleRepository.findLastRepaymentSchedule(loan.getLoanId());

            LoanRepaymentScheduleModel lastSchedule = !schedulesForLoan.isEmpty()
                    ? schedulesForLoan.get(schedulesForLoan.size() - 1)
                    : null;

            // Map<Long, LoanRepaymentScheduleModel> repaymentSchedulesForAccrual = new
            // HashMap<>();
            boolean accrueOnLastScheule = false;

            if (lastSchedule == null) {

                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                        .loanAccountNumber(loan.getLoanAccount())
                        .loanId(loan.getLoanId().toString())
                        .build();
                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                eodLogDataDto.setLogMessage(String.format(
                        "EodActivitiesService | Unable to process interest accrual | No repayment schedule found for Loan id %s",
                        loan.getLoanAccount()));
                eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                eodLogDataDto.setTotalFailed(1);

                log.info("EodActivitiesService | failed : {} | Loan repayment schedule not found",
                        loan.getLoanAccount());

            } else {
                // check if loan is a bullet repayment type
                if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern())) {
                    switch (loan.getBulletType()) {
                        case PRINCIPAL_REPAYMENT:
                            accrueOnLastScheule = false;
                            break;
                        case INTEREST_REPAYMENT:
                            accrueOnLastScheule = true;
                            break;
                        case NO_REPAYMENT:
                            accrueOnLastScheule = true;
                            break;
                    }

                }

            }

            if (accrueOnLastScheule) {
                loanSchedulesForAccrual = loanSchedulesForAccrual.stream()
                        .filter(schedule -> schedule.getId().equals(lastSchedule.getId()))
                        .toList();
            }

            // Let's send log activity even for mature loans where no additional accrual is
            // required.
            if (loanSchedulesForAccrual.isEmpty()) {
                return null;
                //We don't have to explicitly log this just log penalty instead
                //return skipEODAccrualForMatureLoans(loan, eodLogDataDto, eodMessage);

            }

            for (LoanRepaymentScheduleModel scheduleForAccrual : loanSchedulesForAccrual) {

                // check how many days between the last successful accrual and the current date
                // are covered in the gap between the schedule start date and the due date
                LocalDate maxStart = accrualStartDate.isAfter(scheduleForAccrual.getScheduleStartDate())
                        ? accrualStartDate
                        : scheduleForAccrual.getScheduleStartDate();
                LocalDate minEnd = accrualDate.isBefore(scheduleForAccrual.getDueDate()) ? accrualDate
                        : scheduleForAccrual.getDueDate();

                if (maxStart.isAfter(minEnd)) {
                    return skipEODAccrualAlreadySuccessful(loan, eodLogDataDto, eodMessage);
                } else {
                    daysToAccrue = Math.max(ChronoUnit.DAYS.between(maxStart, minEnd), 1);
                }

                int scheduleDays = Math.toIntExact(
                        ChronoUnit.DAYS.between(scheduleForAccrual.getScheduleStartDate(),
                                scheduleForAccrual.getDueDate()));

                // Calculate interest accrued for the day
                BigDecimal singleDayInterest = scheduleForAccrual.getInterest()
                        .divide(BigDecimal.valueOf(scheduleDays), CommonUtil.DECIMAL_RESOLUTION,
                                RoundingMode.HALF_DOWN);

                // get loan product accounting entry detail - let's cache this for efficiency
                // shouldn't have to fetch for every call
                if (inMemoryProductCache.containsKey(loan.getProductId())) {
                    productResponseDto = inMemoryProductCache.get(loan.getProductId());
                } else {
                    productResponseDto = productDetails.retrieveProductDetails(
                            loan.getProductId());
                    inMemoryProductCache.put(loan.getProductId(), productResponseDto);
                }

                try {
                    // If interest accrued is greater than Zero, post the journal and update the
                    // loan repayment schedule
                    totalInterestAccrued = CommonUtil.roundBigDecimalAmount(singleDayInterest
                            .multiply(BigDecimal.valueOf(daysToAccrue)));

                    BigDecimal finalAccruedInterest = totalInterestAccrued;
                    BigDecimal currentAccruedInterest = scheduleForAccrual
                            .getInterestAccrued() != null
                            ? scheduleForAccrual.getInterestAccrued()
                            : BigDecimal.ZERO;

                    if ((totalInterestAccrued.add(currentAccruedInterest))
                            .compareTo(scheduleForAccrual.getInterest()) >= 0) {

                        finalAccruedInterest = scheduleForAccrual.getInterest()
                                .subtract(currentAccruedInterest);
                    }

                    if (finalAccruedInterest
                            .compareTo(BigDecimal.valueOf(
                                    ACCRUAL_FLOOR_THRESHOLD)) > 0) {
                        txnJournalProcessingResult = postInterestAccrual(loan,
                                finalAccruedInterest,
                                productResponseDto, eodLogDataDto.getCobDate());

                        scheduleForAccrual.setInterestAccrued(
                                scheduleForAccrual.getInterestAccrued() != null
                                        ? scheduleForAccrual
                                        .getInterestAccrued()
                                        .add(
                                                finalAccruedInterest)
                                        : finalAccruedInterest);

                        loanRepaymentScheduleRepository.save(scheduleForAccrual);
                    }

                    String successMessageLog = String.format(
                            "Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f  | Interest Accrued posted: %.2f | Days to Accrue: %s | Interest rate %.6f | repayment schedule %s",
                            loan.getLoanAccount(), totalInterestAccrued,
                            finalAccruedInterest, daysToAccrue,
                            loan.getInterestRate(),
                            scheduleForAccrual.getId());

                    EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                    eodAccrualRecord.setLoanId(loan.getLoanId());
                    eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
                    eodAccrualRecord.setAccrualDate(accrualDate);
                    eodAccrualRecord.setAmount(totalInterestAccrued);
                    eodAccrualRecord.setStatus(EODStatusEnum.Successful);
                    eodAccrualRecord.setDescription(successMessageLog);
                    eodAccrualRecordRepository.save(eodAccrualRecord);

                    eodLogDataDto.setActivityStatus(eodStatus);
                    eodLogDataDto.setLogMessage(
                            eodMessage.append("\n").append(successMessageLog).toString());
                    eodLogDataDto.setTotalSuccessful(1);
                    EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                            .calculatedInterest(totalInterestAccrued)
                            .loanAccountNumber(loan.getLoanAccount())
                            .loanId(loan.getLoanId().toString())
                            .interestAccrualLedgerCode(txnJournalProcessingResult != null
                                    ? txnJournalProcessingResult
                                    .getDebitEntries().stream()
                                    .map(DebitEntries::getDebitAccountNumber)
                                    .collect(Collectors
                                            .joining(", "))
                                    : "")
                            .repaymentScheduleId(scheduleForAccrual.getId().toString())
                            .build();
                    eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                    //logEODActivity(eodLogDataDto, executorIsLast);

                    // Capture last successful accrual run date
                    loan.setLastEodDate(accrualDate);
                    loanRepository.save(loan);

                } catch (Exception e) {
                    log.error("Error accruing loans", e);
                    log.error(
                            "EodActivitiesService | Error processsing interest accrual for loan ID ["
                                    + loan.getLoanId()
                                    + "]",
                            e);

                    EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                    eodAccrualRecord.setLoanId(loan.getLoanId());
                    if (scheduleForAccrual != null) {
                        eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
                    }
                    eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
                    eodAccrualRecord.setAmount(totalInterestAccrued);
                    eodAccrualRecord.setStatus(EODStatusEnum.Failed);
                    eodAccrualRecord.setDescription(
                            "Failed to accrue interest for loan ID [" + loan.getLoanId()
                                    + "]"
                                    + CommonUtil.getStackTraceAsString(e, 4));
                    eodAccrualRecordRepository.save(eodAccrualRecord);

                    eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                    eodLogDataDto.setLogMessage(eodMessage.append(String.format(
                                    "EodActivitiesService | accrual processing failed | interest %.2f, on due repayment :%s on loan :%s on loan product :%s",
                                    totalInterestAccrued,
                                    scheduleForAccrual != null ? scheduleForAccrual.getId() : "",
                                    loan.getLoanAccount(),
                                    productResponseDto != null
                                            ? productResponseDto.getResponseData().getName()
                                            : ""))
                            .toString());
                    eodLogDataDto.setTotalFailed(1);

                    EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                            .calculatedInterest(totalInterestAccrued)
                            .loanAccountNumber(loan.getLoanAccount())
                            .loanId(loan.getLoanId().toString())
                            .interestAccrualLedgerCode(txnJournalProcessingResult != null
                                    ? txnJournalProcessingResult
                                    .getDebitEntries().stream()
                                    .map(DebitEntries::getDebitAccountNumber)
                                    .collect(Collectors
                                            .joining(", "))
                                    : "")
                            .reasonForFailure("Failed to accrue interest for loan ID ["
                                    + loan.getLoanAccount() + "]"
                                    + " On loan product: " +
                                    CommonUtil.getStackTraceAsString(e, 4))
                            .build();

                    eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                }

            }

        } catch (Exception e) {
            log.error("Error accruing loans", e);

            log.error(
                    "EodActivitiesService | Error processsing interest accrual for loan ID ["
                            + loan.getLoanId() + "]",
                    e);

            EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
            eodAccrualRecord.setLoanId(loan.getLoanId());
            eodAccrualRecord.setRepaymentScheduleId(null);
            eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
            eodAccrualRecord.setAmount(totalInterestAccrued);
            eodAccrualRecord.setStatus(EODStatusEnum.Failed);
            eodAccrualRecord.setDescription(
                    "Failed to accrue interest for loan ID [" + loan.getLoanId() + "]"
                            + CommonUtil.getStackTraceAsString(e, 4));
            eodAccrualRecordRepository.save(eodAccrualRecord);

            eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
            eodLogDataDto.setLogMessage(eodMessage.append(String.format(
                    "EodActivitiesService | accrual processing failed")
                    + CommonUtil.getStackTraceAsString(e, 4)).toString());
            eodLogDataDto.setTotalFailed(1);

            EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                    .calculatedInterest(totalInterestAccrued)
                    .loanAccountNumber(loan.getLoanAccount())
                    .loanId(loan.getLoanId().toString())
                    .interestAccrualLedgerCode(txnJournalProcessingResult != null
                            ? txnJournalProcessingResult
                            .getDebitEntries().stream()
                            .map(DebitEntries::getDebitAccountNumber)
                            .collect(Collectors
                                    .joining(", "))
                            : "")
                    .reasonForFailure("Failed to accrue interest for loan ID ["
                            + loan.getLoanAccount() + "]"
                            + " On loan product: " +
                            CommonUtil.getStackTraceAsString(e, 4))
                    .build();

            eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

            eodLogDataDto.setHasActivityRunEnded(executorIsLast);
            eodLogDataDto.setTimeStamp(LocalDateTime.now());

            loanRepository.save(loan);

        }

        return eodLogDataDto;

    }


    public InterestAccrualResult calculateInterestAccruedPerContract(LoanModel loan, List<LoanRepaymentScheduleModel> schedulesForLoan, Boolean executorIsLast, EODLogDataDto eodLogDataDto, String accessToken, Map<UUID, ProductResponseDto> inMemoryProductCache) {

                StringBuilder eodMessage = new StringBuilder();
                String eodStatus = null;
                BigDecimal totalInterestAccrued = BigDecimal.ZERO;
                // AccrualTransactionProcessingResult txnJournalProcessingResult = null;
                ProductResponseDto productResponseDto = null;

                EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();

                try {

                        // calculate interest accured for the day
                        log.info("EodActivitiesService | calculating Interest accrued for loan | Loan ID: {}", loan.getLoanId());

                        EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId()).stream().findFirst().orElse(null);

                        /*
                         * Start accruals based on the following
                         * - Last successful EOD run date
                         * - Last successful accrual date
                         * - If not available use the loan disbursement
                         */
                        LocalDate accrualStartDate = accrualRecordModel != null ? accrualRecordModel.getAccrualDate() : loan.getLastEodDate() != null ? loan.getLastEodDate() : loan.getDisburseDate().toLocalDateTime().toLocalDate();

                        // We should trigger from core-banking start date
                        LocalDate accrualDate = eodLogDataDto.getCobDate();

                        // If the accrual start date passed in is in the past... return
                        Long daysToAccrue = Math.max(ChronoUnit.DAYS.between(accrualStartDate, accrualDate), 1);

                        /*
                         * EOD accrual already successfully processed no need to run again...
                         * If the accrual start date passed in is in the past... return
                         */
                        if ((accrualDate.isBefore(accrualStartDate) || accrualDate.equals(accrualStartDate))) {
                                return skipEODAccrualAlreadySuccessfulInBatch(loan, eodLogDataDto, eodMessage);
                        }

                        Set<LoanRepaymentStatus> allowedStatuses = Set.of(
                                LoanRepaymentStatus.LATE,
                                LoanRepaymentStatus.NOT_DUE,
                                LoanRepaymentStatus.PARTIALLY_PAID
                        );

                        List<LoanRepaymentScheduleModel> loanSchedulesForAccrual = schedulesForLoan.stream().filter(schedule -> schedule.getScheduleStartDate().isBefore(eodLogDataDto.getCobDate()) && allowedStatuses.contains(schedule.getPaymentStatus())).toList();

                        LoanRepaymentScheduleModel lastSchedule = !schedulesForLoan.isEmpty() ? schedulesForLoan.get(schedulesForLoan.size() - 1) : null;

                        // Map<Long, LoanRepaymentScheduleModel> repaymentSchedulesForAccrual = new
                        // HashMap<>();
                        boolean accrueOnLastScheule = false;

                        if (lastSchedule == null) {

                                log.info("EodActivitiesService | failed : {} | Loan repayment schedule not found", loan.getLoanAccount());

                                return unableToAccrueScheduleNotFound(loan, eodLogDataDto, eodMessage);

                        } else {
                                // check if loan is a bullet repayment type
                                if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern())) {
                                        switch (loan.getBulletType()) {
                                                case PRINCIPAL_REPAYMENT:
                                                        accrueOnLastScheule = false;
                                                        break;
                                                case INTEREST_REPAYMENT:
                                                        accrueOnLastScheule = true;
                                                        break;
                                                case NO_REPAYMENT:
                                                        accrueOnLastScheule = true;
                                                        break;
                                        }

                                }

                        }

                        if (accrueOnLastScheule) {
                                loanSchedulesForAccrual = loanSchedulesForAccrual.stream().filter(schedule -> schedule.getId().equals(lastSchedule.getId())).toList();
                        }

                        // Let's send log activity even for mature loans where no additional accrual is
                        // required.
                        if (loanSchedulesForAccrual.isEmpty()) {
                                //Should not accrue for loans this should be logging penalty events

                                return null;//skipEODAccrualForMatureLoansInBatch(loan, eodLogDataDto, eodMessage);

                        }

                        for (LoanRepaymentScheduleModel scheduleForAccrual : loanSchedulesForAccrual) {

                                try {
                                        // check how many days between the last successful accrual and the current date
                                        // are covered in the gap between the schedule start date and the due date
                                        LocalDate maxStart = accrualStartDate.isAfter(scheduleForAccrual.getScheduleStartDate()) ? accrualStartDate : scheduleForAccrual.getScheduleStartDate();
                                        LocalDate minEnd = accrualDate.isBefore(scheduleForAccrual.getDueDate()) ? accrualDate : scheduleForAccrual.getDueDate();

                                        if (maxStart.isAfter(minEnd)) {
                                                return skipEODAccrualAlreadySuccessfulInBatch(loan, eodLogDataDto, eodMessage);
                                        } else {
                                                daysToAccrue = Math.max(ChronoUnit.DAYS.between(maxStart, minEnd), 1);
                                        }

                                        int scheduleDays = Math.toIntExact(ChronoUnit.DAYS.between(scheduleForAccrual.getScheduleStartDate(), scheduleForAccrual.getDueDate()));


                                        // get loan product accounting entry detail - let's cache this for efficiency
                                        // shouldn't have to fetch for every call
                                        if (inMemoryProductCache.containsKey(loan.getProductId())) {
                                                productResponseDto = inMemoryProductCache.get(loan.getProductId());
                                        } else {
                                                productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());
                                                inMemoryProductCache.put(loan.getProductId(), productResponseDto);
                                        }


                                        // Calculate interest accrued for the day
                                        BigDecimal singleDayInterest = scheduleForAccrual.getInterest().divide(BigDecimal.valueOf(scheduleDays), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_DOWN);

                                        // If interest accrued is greater than Zero, post the journal and update the
                                        // loan repayment schedule
                                        BigDecimal  totalInterestAccruedw = CommonUtil.roundBigDecimalAmount(singleDayInterest.multiply(BigDecimal.valueOf(daysToAccrue)));

//                                        (1000 * 30 * 10)/100*365

                                        if(loan.getCurrency().equalsIgnoreCase(DEFAULT_CURRENCY)) {
                                                totalNumberOfDays = Year.isLeap(Year.now().getValue()) ? 366 : 365;
                                        }
                                       BigDecimal outstandingPrincipal = scheduleForAccrual.getPrincipal().subtract(scheduleForAccrual.getPrincipalPaid() != null ? scheduleForAccrual.getPrincipalPaid() : BigDecimal.ZERO);
                                        totalInterestAccrued = totalInterestAccrued.add(scheduleForAccrual.getInterest()
                                                .multiply(outstandingPrincipal)
                                                .multiply(BigDecimal.valueOf(daysToAccrue))
                                                .divide(BigDecimal.valueOf(totalNumberOfDays), 10, RoundingMode.HALF_DOWN)
                                                .setScale(2, RoundingMode.HALF_DOWN));

                                        BigDecimal finalAccruedInterest = totalInterestAccrued;
                                        BigDecimal currentAccruedInterest = scheduleForAccrual.getInterestAccrued() != null ? scheduleForAccrual.getInterestAccrued() : BigDecimal.ZERO;

                                        if ((totalInterestAccrued.add(currentAccruedInterest)).compareTo(scheduleForAccrual.getInterest()) >= 0) {

                                                finalAccruedInterest = scheduleForAccrual.getInterest().subtract(currentAccruedInterest);
                                        }

                                        finalAccruedInterest = finalAccruedInterest.compareTo(BigDecimal.ZERO) > 0 ? finalAccruedInterest : BigDecimal.ZERO;
                                        String successMessageLog = String.format("Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f  | Days to Accrue: %s | Principal Amount: %.2f | Interest rate %.6f | repayment schedule %s", loan.getLoanAccount(), finalAccruedInterest, daysToAccrue, loan.getPrincipal(), loan.getInterestRate(), scheduleForAccrual.getId());

                                        // EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                                        eodAccrualRecord.setLoanId(loan.getLoanId());
                                        eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
                                        eodAccrualRecord.setAccrualDate(accrualDate);
                                        eodAccrualRecord.setAmount(finalAccruedInterest);
                                        eodAccrualRecord.setStatus(EODStatusEnum.Successful);
                                        eodAccrualRecord.setDescription(successMessageLog);

                                        eodLogDataDto.setActivityStatus(eodStatus);
                                        eodLogDataDto.setLogMessage(eodMessage.append("\n").append(successMessageLog).toString());
                                        eodLogDataDto.setTotalSuccessful(1);
                                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(finalAccruedInterest).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).repaymentScheduleId(scheduleForAccrual.getId().toString()).build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                        // Capture last successful accrual run date
                                        loan.setLastEodDate(accrualDate);
                                        // loanRepository.save(loan);

                                        scheduleForAccrual.setInterestAccrued(scheduleForAccrual.getInterestAccrued() != null ? scheduleForAccrual.getInterestAccrued().add(finalAccruedInterest) : finalAccruedInterest);

                                        return InterestAccrualResult.builder().interestAccrualAmount(finalAccruedInterest).eodLogDataDto(eodLogDataDto).eodAccrualRecordModel(eodAccrualRecord).loanRepaymentScheduleModel(scheduleForAccrual).loan(loan).build();

                                        // loanRepaymentScheduleRepository.save(scheduleForAccrual);

                                } catch (Exception e) {
                                        log.error("Error accruing loans", e);
                                        log.error("EodActivitiesService | Error processsing interest accrual for loan ID [" + loan.getLoanId() + "]", e);

                                        // EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                                        eodAccrualRecord.setLoanId(loan.getLoanId());
                                        if (scheduleForAccrual != null) {
                                                eodAccrualRecord.setRepaymentScheduleId(scheduleForAccrual.getId());
                                        }
                                        eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
                                        eodAccrualRecord.setAmount(totalInterestAccrued);
                                        eodAccrualRecord.setStatus(EODStatusEnum.Failed);
                                        eodAccrualRecord.setDescription("Failed to accrue interest for loan ID [" + loan.getLoanId() + "]" + CommonUtil.getStackTraceAsString(e, 4));
                                        eodAccrualRecordRepository.save(eodAccrualRecord);

                                        eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                                        eodLogDataDto.setLogMessage(eodMessage.append(String.format("EodActivitiesService | accrual processing failed | interest %.2f, on due repayment :%s on loan :%s on loan product :%s", totalInterestAccrued, scheduleForAccrual != null ? scheduleForAccrual.getId() : "", loan.getLoanAccount(), productResponseDto != null ? productResponseDto.getResponseData().getName() : "")).toString());
                                        eodLogDataDto.setTotalFailed(1);

                                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(totalInterestAccrued).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanAccount() + "]" + " On loan product: " + CommonUtil.getStackTraceAsString(e, 4)).build();

                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast);
                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                        return InterestAccrualResult.builder().eodAccrualRecordModel(eodAccrualRecord).eodLogDataDto(eodLogDataDto).build();
                                }

                        }

                } catch (Exception e) {
                        log.error("Error accruing loans", e);

                        log.error("EodActivitiesService | Error processsing interest accrual for loan ID [" + loan.getLoanId() + "]", e);

                        eodAccrualRecord.setLoanId(loan.getLoanId());
                        eodAccrualRecord.setRepaymentScheduleId(null);
                        eodAccrualRecord.setAccrualDate(eodLogDataDto.getCobDate());
                        eodAccrualRecord.setAmount(totalInterestAccrued);
                        eodAccrualRecord.setStatus(EODStatusEnum.Failed);
                        eodAccrualRecord.setDescription("Failed to accrue interest for loan ID [" + loan.getLoanId() + "]" + CommonUtil.getStackTraceAsString(e, 4));
                        eodAccrualRecordRepository.save(eodAccrualRecord);

                        eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                        eodLogDataDto.setLogMessage(eodMessage.append(String.format("EodActivitiesService | accrual processing failed") + CommonUtil.getStackTraceAsString(e, 4)).toString());
                        eodLogDataDto.setTotalFailed(1);

                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(totalInterestAccrued).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanAccount() + "]" + " On loan product: " + CommonUtil.getStackTraceAsString(e, 4)).build();

                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                        eodLogDataDto.setHasActivityRunEnded(executorIsLast);
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        return InterestAccrualResult.builder().eodAccrualRecordModel(eodAccrualRecord).eodLogDataDto(eodLogDataDto).build();

                }
                return InterestAccrualResult.builder().eodAccrualRecordModel(eodAccrualRecord).eodLogDataDto(eodLogDataDto).build();
        }

//        @NotNull
//        private static EODLogDataDto skipEODAccrualAlreadySuccessful(LoanModel loan, EODLogDataDto eodLogDataDto, StringBuilder eodMessage)
//        {
//                String eodStatus;
//                eodStatus = EODStatusEnum.Successful.name();
//                eodMessage.append(String.format("\nEodActivitiesService | Skipping | Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));
//
//                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
//                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
//                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Skipping |  Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));
//                eodLogDataDto.setTotalSuccessful(1);
//                eodLogDataDto.setActivityStatus(eodStatus);
//                eodLogDataDto.setLogMessage(eodMessage.toString());
//
//                return eodLogDataDto;
//        }

    @NotNull
    private static EODLogDataDto skipEODAccrualAlreadySuccessful(LoanModel loan, EODLogDataDto eodLogDataDto,
                                                                 StringBuilder eodMessage) {
        String eodStatus;
        eodStatus = EODStatusEnum.Successful.name();
        eodMessage.append(String.format(
                "\nEodActivitiesService | Skipping | Interest accrual for loan :%s already Successfully processed",
                loan.getLoanAccount()));

        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                .loanAccountNumber(loan.getLoanAccount())
                .loanId(loan.getLoanId().toString())
                .build();
        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
        eodLogDataDto.setLogMessage(String.format(
                "EodActivitiesService | Skipping |  Interest accrual for loan :%s already Successfully processed",
                loan.getLoanAccount()));
        eodLogDataDto.setTotalSuccessful(1);
        eodLogDataDto.setActivityStatus(eodStatus);
        eodLogDataDto.setLogMessage(eodMessage.toString());

        return eodLogDataDto;
    }


    @NotNull
        private static EODLogDataDto skipEODAccrualForMatureLoans(LoanModel loan, EODLogDataDto eodLogDataDto, StringBuilder eodMessage) {
                String eodStatus;
                eodStatus = EODStatusEnum.Successful.name();
                eodMessage.append(String.format("EodActivitiesService | Skipping | Interest accrual for loan :%s already matured", loan.getLoanAccount()));

                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Skipping |  Interest accrual for loan :%s already matured", loan.getLoanAccount()));
                eodLogDataDto.setTotalSuccessful(1);
                eodLogDataDto.setActivityStatus(eodStatus);
                eodLogDataDto.setLogMessage(eodMessage.toString());

                return eodLogDataDto;
        }

        @NotNull
        private static InterestAccrualResult skipEODAccrualAlreadySuccessfulInBatch(LoanModel loan, EODLogDataDto eodLogDataDto, StringBuilder eodMessage) {
                String eodStatus;
                eodStatus = EODStatusEnum.Successful.name();
                eodMessage.append(String.format("\nEodActivitiesService | Skipping | Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));

                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Skipping |  Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));
                eodLogDataDto.setTotalSuccessful(1);
                eodLogDataDto.setActivityStatus(eodStatus);
                eodLogDataDto.setLogMessage(eodMessage.toString());

                return InterestAccrualResult.builder().eodLogDataDto(eodLogDataDto).build();
        }

        @NotNull
        private static InterestAccrualResult skipEODAccrualForMatureLoansInBatch(LoanModel loan, EODLogDataDto eodLogDataDto, StringBuilder eodMessage) {
                String eodStatus;
                eodStatus = EODStatusEnum.Successful.name();
                eodMessage.append(String.format("EodActivitiesService | Skipping | Interest accrual for loan :%s no pending schedules for interest accrual found", loan.getLoanAccount()));

                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Skipping |  Interest accrual for loan :%s no schedules for interest accrual found", loan.getLoanAccount()));
                eodLogDataDto.setTotalSuccessful(1);
                eodLogDataDto.setActivityStatus(eodStatus);
                eodLogDataDto.setLogMessage(eodMessage.toString());

                return InterestAccrualResult.builder().eodLogDataDto(eodLogDataDto).build();
        }

        private static InterestAccrualResult unableToAccrueScheduleNotFound(LoanModel loan, EODLogDataDto eodLogDataDto, StringBuilder eodMessage) {


                eodMessage.append(String.format("EodActivitiesService | Unable to process interest accrual | No repayment schedule found for Loan id %s", loan.getLoanAccount()));

                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).build();
                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                eodLogDataDto.setLogMessage(String.format("EodActivitiesService | Unable to process interest accrual | No repayment schedule found for Loan id %s", loan.getLoanAccount()));
                eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                eodLogDataDto.setTotalFailed(1);

                return InterestAccrualResult.builder().eodLogDataDto(eodLogDataDto).build();
        }

        public SingleLoanAccuralResponseDto triggerIndividualLoanAccrual(SingleLoanAccuralRequestDto singleLoanAccuralRequestDto) {

                SingleLoanAccuralResponseDto singleLoanAccuralResponseDto = new SingleLoanAccuralResponseDto();

                LoanModel loan = loanRepository.findById(singleLoanAccuralRequestDto.getLoanId()).orElse(null);

                if (loan == null) {
                        throw new NotFoundException("Loan not found");
                }

                // get product
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

                if (productResponseDto == null) {
                        throw new NotFoundException("Product not found");
                }

                EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId()).stream().findFirst().orElse(null);

                LocalDate accrualStartDate = accrualRecordModel != null ? accrualRecordModel.getAccrualDate() : loan.getLastEodDate() != null ? loan.getLastEodDate() : loan.getDisburseDate().toLocalDateTime().toLocalDate();


                // If the accrual start date passed in is in the past... return
                Long daysToAccrue = Math.max(ChronoUnit.DAYS.between(accrualStartDate, singleLoanAccuralRequestDto.getRunDate()), 1);

                /*
                 * EOD accrual already successfully processed no need to run again...
                 * If the accrual start date passed in is in the past... return
                 */
                if ((singleLoanAccuralRequestDto.getRunDate().isBefore(accrualStartDate) || singleLoanAccuralRequestDto.getRunDate().equals(accrualStartDate))) {
                        throw new NotFoundException("EOD accrual already successfully processed no need to run again...");
                }

                List<LoanRepaymentScheduleModel> schedulesForLoan = loanRepaymentScheduleRepository.findAllUnpaidSchedulesIncludeNotDueAndPartiallyPaidByLoanId(loan.getLoanId());

                if (schedulesForLoan.isEmpty()) {
                        throw new NotFoundException("No schedules found for loan");
                }

                // check if loan is a bullet repayment type
                boolean accrueOnLastScheule = false;
                if (LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern())) {
                        switch (loan.getBulletType()) {
                                case PRINCIPAL_REPAYMENT:
                                        accrueOnLastScheule = false;
                                        break;
                                case INTEREST_REPAYMENT:
                                        accrueOnLastScheule = true;
                                        break;
                                case NO_REPAYMENT:
                                        accrueOnLastScheule = true;
                                        break;
                        }

                }

                // loop through schedules and accrual interest
                for (LoanRepaymentScheduleModel schedule : schedulesForLoan) {

                        // check if the schedule is due for accrual
                        if (!schedule.getScheduleStartDate().isAfter(singleLoanAccuralRequestDto.getRunDate())) {
                                continue;
                        }

                        //check is this is the last schedule
                        if (!(accrueOnLastScheule && schedule.getId().equals(schedulesForLoan.get(schedulesForLoan.size() - 1).getId())) && accrueOnLastScheule) {
                                continue;
                        }

                        // get daily interest value for the schedule
                        Long loanScheduleDays = Math.max(ChronoUnit.DAYS.between(schedule.getScheduleStartDate(), schedule.getDueDate()), 1);
                        BigDecimal dailyInterest = Optional.ofNullable(schedule.getInterest()).orElse(BigDecimal.ZERO).divide(BigDecimal.valueOf(loanScheduleDays), 2, RoundingMode.HALF_UP);
                        log.info("Daily interest: {}:", dailyInterest);
                        log.info("Days to accrue: {}:", daysToAccrue);

                        BigDecimal totalInterestDueForAccural = Optional.of(dailyInterest).orElse(BigDecimal.ZERO).multiply(BigDecimal.valueOf(daysToAccrue));
                        BigDecimal totalInterestAccrued = BigDecimal.ZERO;
                        BigDecimal interestAccrued = Optional.ofNullable(schedule.getInterestAccrued()).orElse(BigDecimal.ZERO);
                        log.info("Interest Accrued: {}:", interestAccrued);
                        log.info("Total interest Due for accrual: {}:", totalInterestDueForAccural);

                        // check if the total interest due for accural is greater than the accured in amount for the schedule
                        if (totalInterestDueForAccural.compareTo(interestAccrued) > 0) {
                                totalInterestAccrued = totalInterestDueForAccural.subtract(interestAccrued);
                        } else {
                                continue;
                        }

                        try {
                                postInterestAccrual(loan, totalInterestAccrued, productResponseDto, singleLoanAccuralRequestDto.getRunDate());
                                singleLoanAccuralResponseDto.setAccuredInterest(totalInterestAccrued);
                                singleLoanAccuralResponseDto.setDaysAccrued(daysToAccrue.intValue());
                                singleLoanAccuralResponseDto.setTotalAccruedInterest(totalInterestDueForAccural);
                                singleLoanAccuralResponseDto.setMessage("Interest accrued for loan: " + loan.getLoanAccount() + " - " + totalInterestAccrued);

                        } catch (Exception e) {
                                throw new LoanAccrualException("Error accruing interest for loan: " + loan.getLoanAccount() + " - " + e.getMessage());
                        }

                        log.info("Total interest accrued, {}", totalInterestAccrued);

                        // update schedule
                        schedule.setInterestAccrued(Optional.ofNullable(schedule.getInterestAccrued()).orElse(BigDecimal.ZERO).add(totalInterestAccrued));
                        loanRepaymentScheduleRepository.save(schedule);

                        // update accrual record
                        EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                        eodAccrualRecord.setLoanId(loan.getLoanId());
                        eodAccrualRecord.setRepaymentScheduleId(schedule.getId());
                        eodAccrualRecord.setAccrualDate(singleLoanAccuralRequestDto.getRunDate());
                        eodAccrualRecord.setAmount(totalInterestAccrued);
                        eodAccrualRecord.setStatus(EODStatusEnum.Successful);
                        eodAccrualRecord.setDescription("Interest accrued for loan: " + loan.getLoanAccount() + " - " + totalInterestAccrued);
                        eodAccrualRecordRepository.save(eodAccrualRecord);

                }

                return singleLoanAccuralResponseDto;
        }

        /// //////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

        public EODLogDataDto initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto, int totalCount, String activityName) {

                EODLogDataDto eodLogDataDtoTemplate = new EODLogDataDto();

                eodLogDataDtoTemplate.setEocRunId(eodRunTriggerDto.getEocRunId());
                eodLogDataDtoTemplate.setEocRunName(eodRunTriggerDto.getEocRunName());
                eodLogDataDtoTemplate.setStageId(eodRunTriggerDto.getStageId());
                eodLogDataDtoTemplate.setStageName(eodRunTriggerDto.getStageName());
                eodLogDataDtoTemplate.setModule(eodRunTriggerDto.getModule());
                eodLogDataDtoTemplate.setImpactedDatabaseTables(List.of("lm_loan_repayment_schedule"));
                eodLogDataDtoTemplate.setBranchCode(eodRunTriggerDto.getBranchCode());
                eodLogDataDtoTemplate.setBranchName(eodRunTriggerDto.getBranchName());
                eodLogDataDtoTemplate.setTotalNumberOfStages(eodRunTriggerDto.getTotalNumberOfStages());
                eodLogDataDtoTemplate.setTotalNumberOfActivities(eodRunTriggerDto.getTotalNumberOfActivities());
                eodLogDataDtoTemplate.setLogLevel("Info");
                eodLogDataDtoTemplate.setTotalCount(totalCount);
                eodLogDataDtoTemplate.setSortCode(eodRunTriggerDto.getSortCode());
                eodLogDataDtoTemplate.setCoreBankingDate(eodRunTriggerDto.getCoreBankingDate());
                eodLogDataDtoTemplate.setCobDate(eodRunTriggerDto.getCobDate());
                eodLogDataDtoTemplate.setRetry(eodRunTriggerDto.isRetry());

                eodLogDataDtoTemplate.setActivityId(eodRunTriggerDto.getActivityId());
                eodLogDataDtoTemplate.setActivityName(activityName);

                List<EODLogDataDto> eodLogDataDtos = new ArrayList<>();

                // Log EOD session start
                EODLogDataDto eodLogDataDto = createEODLogDataFromTemplate(eodLogDataDtoTemplate);

                eodLogDataDto.setActivityStatus("Initiated");
                eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                // If total count is zero then flag will return false
                logEODActivity(eodLogDataDto, totalCount == 0);

                return eodLogDataDtoTemplate;

        }

//        public void logEODActivity(EODLogDataDto eodLogDataDto, boolean hasEocRunEnded) {
//
//                try {
//                        EODLogDto eodLogDto = new EODLogDto();
//
//                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
//
//                        eodLogDto.setLogData(List.of(eodLogDataDto));
//
//                        eodActivityLoggingClient.logEODActivity(eodLogDto);
//
//                        log.info("logging EOC accrual activity {}", eodLogDto.toString());
//
//                        // Run notification if Activity has ended
//                        if (hasEocRunEnded) {
//                                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder().ActivityRunId(eodLogDataDto.getEocRunId()).Status(true).CurrentlyRunningEoCId(eodLogDataDto.getEocRunId()).CycleId(eodLogDataDto.getEocRunId()).BranchCode(eodLogDataDto.getBranchCode()).BranchName(eodLogDataDto.getBranchName()).build();
//                                eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);
//
//                                // Send notification to Kafka
//                                UpdateActivityRunStatusRequestDto updateActivityRunStatusRequestDto = new UpdateActivityRunStatusRequestDto();
//                                updateActivityRunStatusRequestDto.setEocRunId(eodLogDataDto.getEocRunId());
//                                updateActivityRunStatusRequestDto.setActivityId(eodLogDataDto.getActivityId());
//                                updateActivityRunStatusRequestDto.setStatus(EODStatusEnum.Successful.name());
//                                updateActivityRunStatusRequestDto.setTotalVolumesToBeProcessed(loansForInterestAccrualCount);
//                                updateActivityRunStatusRequestDto.setTotalVolumesProcessed(totalInterestAccrualProcessedCount);
//                                updateActivityRunStatusRequestDto.setTotalVolumesFailed(totalInterestAccrualFailedCount);
//                                updateActivityRunStatusRequestDto.setTotalVolumesSkipped(totalInterestAccrualSkippedCount);
//                                updateActivityRunStatusRequestDto.setTotalVolumePassed(totalInterestAccrualSuccessCount);
//
//                                kafkaProducer.sendMessage(updateActivityRunStatusRequestDto.toString(), EOC_KAFKA_TOPIC);
//
//                        }
//                } catch (Exception ex) {
//                        log.info("Error logging EOC accrual activity {}", ex.getMessage());
//                }
//
//        }


    public void logEODActivity(EODLogDataDto eodLogDataDto, boolean hasEocRunEnded) {

        try {
            EODLogDto eodLogDto = new EODLogDto();

            eodLogDataDto.setTimeStamp(LocalDateTime.now());

            eodLogDto.setLogData(List.of(eodLogDataDto));

            eodActivityLoggingClient.logEODActivity(eodLogDto);

            log.info("logging EOC accrual activity {}", eodLogDto.toString());

            // Run notification if Activity has ended
            if (hasEocRunEnded) {
                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
                        .ActivityRunId(eodLogDataDto.getEocRunId())
                        .Status(true)
                        .CurrentlyRunningEoCId(eodLogDataDto.getEocRunId())
                        .CycleId(eodLogDataDto.getEocRunId())
                        .BranchCode(eodLogDataDto.getBranchCode())
                        .BranchName(eodLogDataDto.getBranchName())
                        .build();
                eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);

                // Send notification to Kafka
                UpdateActivityRunStatusRequestDto updateActivityRunStatusRequestDto = new UpdateActivityRunStatusRequestDto();
                updateActivityRunStatusRequestDto.setEocRunId(eodLogDataDto.getEocRunId());
                updateActivityRunStatusRequestDto.setActivityId(eodLogDataDto.getActivityId());
                updateActivityRunStatusRequestDto.setStatus(EODStatusEnum.Successful.name());
                updateActivityRunStatusRequestDto
                        .setTotalVolumesToBeProcessed(loansForInterestAccrualCount);
                updateActivityRunStatusRequestDto
                        .setTotalVolumesProcessed(totalInterestAccrualProcessedCount);
                updateActivityRunStatusRequestDto
                        .setTotalVolumesFailed(totalInterestAccrualFailedCount);
                updateActivityRunStatusRequestDto
                        .setTotalVolumesSkipped(totalInterestAccrualSkippedCount);
                updateActivityRunStatusRequestDto
                        .setTotalVolumePassed(totalInterestAccrualSuccessCount);

                kafkaProducer.sendMessage(updateActivityRunStatusRequestDto.toString(),
                        EOC_KAFKA_TOPIC);

            }
        } catch (Exception ex) {
            log.info("Error logging EOC accrual activity {}", ex.getMessage());
        }

    }


//    private AccrualTransactionProcessingResult postInterestAccrual(LoanModel loan, BigDecimal interestAccrued,
//                                                                   ProductResponseDto productResponseDto,
//                                                                   LocalDate cobDate) throws Exception {
//
//                List<CreditEntries> creditEntries = new ArrayList<>();
//                List<DebitEntries> debitEntries = new ArrayList<>();
//
//                log.info("EodActivitiesService | productResponseDto | {}", objectMapper.writeValueAsString(productResponseDto.getResponseData()));
//
//                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.InterestAccrual);
//
//                if (!accountingEntry.isPresent()) {
//                        log.error("EodActivitiesService | No accounting entry found for interest accrual | Loan ID: {}", loan.getLoanId());
//
//                        throw new LoanAccrualException(String.format("Interest Accrual failed - No accounting entries found for interest accrual: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));
//
//                }
//
//                accountingEntry.get().getAccountingEntryLedgers()
//                        // Filter for empty ledgers
//                        .stream().filter(ledger -> StringUtils.isNotBlank(ledger.getAccountNumber())).forEach(ledger -> {
//                                if (ledger.getType().equalsIgnoreCase("Debit")) {
//                                        DebitEntries debitEntry = DebitEntries.builder().debitAccountNumber(ledger.getAccountNumber()).debitNarration(String.format("Interest Accrual - Loan Product: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount())).debitAmount(interestAccrued).build();
//
//                                        debitEntries.add(debitEntry);
//                                } else {
//                                        CreditEntries creditEntry = CreditEntries.builder().creditAccountNumber(ledger.getAccountNumber()).creditNarration(String.format("Interest Accrual - Loan Product: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount())).creditAmount(interestAccrued).build();
//
//                                        creditEntries.add(creditEntry);
//                                }
//
//                        });
//
//                // Validate correctness of ledger entries
//                if (debitEntries.isEmpty()) { // The debit entries for the ledger have to be populated
//
//                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual receivable ledger is missing - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));
//
//                } else if (creditEntries.isEmpty()) { // The credit entries for the ledger have to be populated
//
//                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual revenue ledger is missing - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));
//
//                } else if (debitEntries.size() != creditEntries.size()) { // The number of debit and credit entries have
//                        // to be
//                        // the same
//                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - mismatch number of debit ledgers are not equal to number of credit ledgers - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));
//                }
//
//                TransactionJournalDto transactionJournalDto = null;
//                JournalResponseStatus journalResponseStatus = null;
//
//                try {
//                        transactionJournalDto = TransactionJournalDto.builder().requestId(UUID.randomUUID().toString()).initiatedBy(SYSTEM_NAME).approvedBy(SYSTEM_NAME).loanContractId(loan.getLoanId().toString()).transactionCategory(TRANSACTION_CATEGORY).transactionSource(TRANSACTION_SOURCE).transactionSubSource(TRANSACTION_SUBSOURCE).initiatedByBranchCode(loan.getInitiatorBranch()).approvedByBranchCode(loan.getReviewerBranch()).thirdPartySource(SYSTEM_NAME).currencyCode(loan.getCurrency()).approvedDate(getUTCDateTimeStampAt2AM()).initiatedDate(getUTCDateTimeStampAt2AM()).valueDate(String.valueOf(cobDate)).loanContractId(loan.getLoanAccount()).isFuture(false).isCrossCurrency(false).channelId(CHANNEL_ID).creditEntries(creditEntries).debitEntries(debitEntries).build();
//
//                        // Post Journal accrued to customer account
//                        journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
//                        log.info("EodActivitiesService | Interest accured journal posted | {}", journalResponseStatus.getJournal_response_body());
//
//                } catch (Exception e) {
//                        log.error("EODInterestAccrualService | Error processing accrual | " + interestAccrued + " on loan " + ", loan product: " + productResponseDto.getResponseData().getName(), e);
//
//                        String eodMessage = String.format("Interest accrual  journal posting failed for loan account %s: on product: %s, Error details: request: %s, response: %s, stack-trace: %s", loan.getLoanAccount(), productResponseDto.getResponseData().getName(), transactionJournalDto != null ? objectMapper.writeValueAsString(transactionJournalDto) : "", journalResponseStatus != null ? objectMapper.writeValueAsString(journalResponseStatus) : "", CommonUtil.getStackTraceAsString(e, 4));
//
//                        throw new LoanAccrualException(eodMessage);
//                }
//
//                return new AccrualTransactionProcessingResult(transactionJournalDto, journalResponseStatus, debitEntries, creditEntries);
//
//        }

    private AccrualTransactionProcessingResult postInterestAccrual(LoanModel loan,
                                                                   BigDecimal interestAccrued, ProductResponseDto productResponseDto, LocalDate cobDate)
            throws Exception {

        List<CreditEntries> creditEntries = new ArrayList<>();
        List<DebitEntries> debitEntries = new ArrayList<>();

        log.info("EodActivitiesService | productResponseDto | {}",
                objectMapper.writeValueAsString(productResponseDto.getResponseData()));

        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                productResponseDto.getResponseData().getAccountingEntries(),
                AccountEventEnum.InterestAccrual);

        if (!accountingEntry.isPresent()) {
            log.error("EodActivitiesService | No accounting entry found for interest accrual | Loan ID: {}",
                    loan.getLoanId());

            throw new LoanAccrualException(String.format(
                    "Interest Accrual failed - No accounting entries found for interest accrual: %s - Loan Ref: %s",
                    loan.getProductName(), loan.getLoanAccount()));

        }

        accountingEntry.get().getAccountingEntryLedgers()
                // Filter for empty ledgers
                .stream().filter(ledger -> StringUtils.isNotBlank(ledger.getAccountNumber()))
                .forEach(ledger -> {
                    if (ledger.getType().equalsIgnoreCase("Debit")) {
                        DebitEntries debitEntry = DebitEntries.builder()
                                .debitAccountNumber(ledger.getAccountNumber())
                                .debitNarration(String.format(
                                        "Interest Accrual - Loan Product: %s - Loan Ref: %s",
                                        loan.getProductName(),
                                        loan.getLoanAccount()))
                                .debitAmount(interestAccrued)
                                .build();

                        debitEntries.add(debitEntry);
                    } else {
                        CreditEntries creditEntry = CreditEntries.builder()
                                .creditAccountNumber(ledger.getAccountNumber())
                                .creditNarration(String.format(
                                        "Interest Accrual - Loan Product: %s - Loan Ref: %s",
                                        loan.getProductName(),
                                        loan.getLoanAccount()))
                                .creditAmount(interestAccrued)
                                .build();

                        creditEntries.add(creditEntry);
                    }

                });

        // Validate correctness of ledger entries
        if (debitEntries.isEmpty()) { // The debit entries for the ledger have to be populated

            throw new LoanAccrualException(String.format(
                    "Interest Accrual failed - Loan Product: %s - accrual receivable ledger is missing - Loan Ref: %s",
                    loan.getProductName(), loan.getLoanAccount()));

        } else if (creditEntries.isEmpty()) { // The credit entries for the ledger have to be populated

            throw new LoanAccrualException(String.format(
                    "Interest Accrual failed - Loan Product: %s - accrual revenue ledger is missing - Loan Ref: %s",
                    loan.getProductName(), loan.getLoanAccount()));

        } else if (debitEntries.size() != creditEntries.size()) { // The number of debit and credit entries have
            // to be
            // the same
            throw new LoanAccrualException(String.format(
                    "Interest Accrual failed - Loan Product: %s - mismatch number of debit ledgers are not equal to number of credit ledgers - Loan Ref: %s",
                    loan.getProductName(), loan.getLoanAccount()));
        }

        TransactionJournalDto transactionJournalDto = null;
        JournalResponseStatus journalResponseStatus = null;

        try {
            transactionJournalDto = TransactionJournalDto.builder()
                    .requestId(UUID.randomUUID().toString())
                    .initiatedBy(SYSTEM_NAME)
                    .approvedBy(SYSTEM_NAME)
                    .loanContractId(loan.getLoanId().toString())
                    .transactionCategory(TRANSACTION_CATEGORY_SYSTEM)
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStampAt2AM())
                    .initiatedDate(getUTCDateTimeStampAt2AM())
                    .valueDate(String.valueOf(cobDate))
                    .loanContractId(loan.getLoanAccount())
                    .isFuture(false)
                    .isCrossCurrency(false)
                    .channelId(CHANNEL_ID)
                    .creditEntries(creditEntries)
                    .debitEntries(debitEntries)
                    .build();

            // Post Journal accrued to customer account
            journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
            log.info("EodActivitiesService | Interest accured journal posted | {}",
                    journalResponseStatus.getJournal_response_body());

        } catch (Exception e) {
            log.error("EODInterestAccrualService | Error processing accrual | "
                    + interestAccrued + " on loan " + ", loan product: "
                    + productResponseDto.getResponseData().getName(), e);

            String eodMessage = String.format(
                    "Interest accrual  journal posting failed for loan account %s: on product: %s, Error details: request: %s, response: %s, stack-trace: %s",
                    loan.getLoanAccount(),
                    productResponseDto.getResponseData().getName(),
                    transactionJournalDto != null
                            ? objectMapper.writeValueAsString(transactionJournalDto)
                            : "",
                    journalResponseStatus != null
                            ? objectMapper.writeValueAsString(journalResponseStatus)
                            : "",
                    CommonUtil.getStackTraceAsString(e, 4));

            throw new LoanAccrualException(eodMessage);
        }

        return new AccrualTransactionProcessingResult(transactionJournalDto, journalResponseStatus,
                debitEntries,
                creditEntries);

    }

    private AccrualTransactionProcessingResult postInterestAccrualJournalPerProduct(BigDecimal interestAccrued, ProductResponseDto productResponseDto, LocalDate cobDate) throws Exception {

                List<CreditEntries> creditEntries = new ArrayList<>();
                List<DebitEntries> debitEntries = new ArrayList<>();

                log.info("EodActivitiesService | productResponseDto | {}", objectMapper.writeValueAsString(productResponseDto.getResponseData()));

                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.InterestAccrual);

                if (!accountingEntry.isPresent()) {
                        log.error("EodActivitiesService | No accounting entry found for interest accrual | Product ID: {}", productResponseDto.getResponseData().getName());

                        throw new LoanAccrualException(String.format("Interest Accrual failed - No accounting entries found for interest accrual: %s - Loan Ref: %s", productResponseDto.getResponseData().getName()));

                }

                accountingEntry.get().getAccountingEntryLedgers()
                        // Filter for empty ledgers
                        .stream().filter(ledger -> StringUtils.isNotBlank(ledger.getAccountNumber())).forEach(ledger -> {
                                if (ledger.getType().equalsIgnoreCase("Debit")) {
                                        DebitEntries debitEntry = DebitEntries.builder().debitAccountNumber(ledger.getAccountNumber()).debitNarration(String.format("Interest Accrual - Loan Product: %s", productResponseDto.getResponseData().getName())).debitAmount(interestAccrued).build();

                                        debitEntries.add(debitEntry);
                                } else {
                                        CreditEntries creditEntry = CreditEntries.builder().creditAccountNumber(ledger.getAccountNumber()).creditNarration(String.format("Interest Accrual - Loan Product: %s", productResponseDto.getResponseData().getName())).creditAmount(interestAccrued).build();

                                        creditEntries.add(creditEntry);
                                }

                        });

                // Validate correctness of ledger entries
                if (debitEntries.isEmpty()) { // The debit entries for the ledger have to be populated

                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual receivable ledger is missing", productResponseDto.getResponseData().getName()));

                } else if (creditEntries.isEmpty()) { // The credit entries for the ledger have to be populated

                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual revenue ledger is missing", productResponseDto.getResponseData().getName()));

                } else if (debitEntries.size() != creditEntries.size()) { // The number of debit and credit entries have
                        // to be
                        // the same
                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - mismatch number of debit ledgers are not equal to number of credit ledgers", productResponseDto.getResponseData().getName()));
                }

                TransactionJournalDto transactionJournalDto = null;
                JournalResponseStatus journalResponseStatus = null;

                try {
                        transactionJournalDto = TransactionJournalDto.builder().requestId(UUID.randomUUID().toString()).initiatedBy(SYSTEM_NAME).approvedBy(SYSTEM_NAME)
                                // .loanContractId(loan.getLoanId().toString())
                                .transactionCategory(TRANSACTION_CATEGORY).transactionSource(TRANSACTION_SOURCE).transactionSubSource(TRANSACTION_SUBSOURCE).initiatedByBranchCode("HQ").approvedByBranchCode("HQ").thirdPartySource(SYSTEM_NAME).currencyCode(productResponseDto.getResponseData().getCurrency()).approvedDate(getUTCDateTimeStampAt2AM()).initiatedDate(getUTCDateTimeStampAt2AM()).valueDate(String.valueOf(cobDate))
                                // .loanContractId(loan.getLoanAccount())
                                .isFuture(false).isCrossCurrency(false).channelId(CHANNEL_ID).creditEntries(creditEntries).debitEntries(debitEntries).build();

                        // Post Journal accrued to customer account
                        journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
                        log.info("EodActivitiesService | Interest accured journal posted | {}", journalResponseStatus.getJournal_response_body());

                } catch (Exception e) {
                        log.error("EODInterestAccrualService | Error processing accrual | " + interestAccrued + " on " + " loan product: " + productResponseDto.getResponseData().getName(), e);

                        String eodMessage = String.format("Interest accrual  journal posting failed for loan product: %s, Error details: request: %s, response: %s, stack-trace: %s", productResponseDto.getResponseData().getName(), transactionJournalDto != null ? objectMapper.writeValueAsString(transactionJournalDto) : "", journalResponseStatus != null ? objectMapper.writeValueAsString(journalResponseStatus) : "", CommonUtil.getStackTraceAsString(e, 4));

                        throw new LoanAccrualException(eodMessage);
                }

                return new AccrualTransactionProcessingResult(transactionJournalDto, journalResponseStatus, debitEntries, creditEntries);

        }

        public List<EODAccrualRecordModel> getRecords() {
                return eodAccrualRecordRepository.findAll();
        }

        @SuppressWarnings("unused")
//        private void calculatePenalties(LoanModel loan, LoanRepaymentScheduleModel schedule, Map<UUID,
//                ProductResponseDto> inMemoryProductCache, EODLogDataDto penaltyEodLogDataDto) {
//
//                try {
//
//                        ProductResponseDto productResponseDto = null;
//
//                        if (inMemoryProductCache.containsKey(loan.getProductId())) {
//                                productResponseDto = inMemoryProductCache.get(loan.getProductId());
//                        } else {
//                                productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());
//
//                                inMemoryProductCache.put(loan.getProductId(), productResponseDto);
//                        }
//
//                        String accessToken = CommonUtil.getCurrentUserToken();
//
//                        if (productResponseDto.getResponseData().isHasPenalty()) {
//                                log.info("EodActivitiesService | CALCULATING LATE PENALTIES | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");
//
//                                // calculate penalty
//                                // get number days between grace period and now
//                                // TODO: Penalty calculation (i.e. grace period) should be based on loan product
//                                // configuration, this has been hardcoded for now till implementation is done on
//                                // Credit factory
//
//                                EODPenaltyRecordModel penaltyAccrualRecordModel = eodPenaltyRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId()).stream().findFirst().orElse(null);
//
//                                LocalDate penaltyStartDate = schedule.getGracePeriod() != null ? schedule.getGracePeriod() : schedule.getDueDate().plusDays(DEFAULT_GRACE_PERIOD_DAYS);
//
//                                LocalDate penaltyAccrualStartDate = penaltyAccrualRecordModel != null ? penaltyAccrualRecordModel.getAccrualDate().plusDays(1) : penaltyStartDate.plusDays(1);
//                                //Avoid negative interest accrual
//
//                                if (penaltyEodLogDataDto.getCobDate().isBefore(penaltyAccrualStartDate)) {
//                                        return;
//                                }
//
//                                BigDecimal daysPastDue = BigDecimal.valueOf(Math.max(ChronoUnit.DAYS.between(penaltyAccrualStartDate, penaltyEodLogDataDto.getCobDate()), 1));
//
//                                BigDecimal oldPenalty = schedule.getPenalty() != null ? schedule.getPenalty() : BigDecimal.ZERO;
//
//                                // accure penalty as sum of interest rate + penalty rate
//                                if (productResponseDto.getResponseData().isHasPenalty()) {
//                                        // do not accure penalty if interest rate is zero
//                                        if (loan.getInterestRate().compareTo(BigDecimal.ZERO) == 0) {
//                                                String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "], interest rate on account has been zeroed";
//
//                                                EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
//                                                penaltyRecord.setLoanId(loan.getLoanId());
//                                                penaltyRecord.setRepaymentScheduleId(schedule.getId());
//                                                penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
//                                                penaltyRecord.setPenalty(BigDecimal.ZERO);
//                                                penaltyRecord.setStatus(EODStatusEnum.Failed);
//                                                penaltyRecord.setDescription(returnMessage);
//
//                                                eodPenaltyRecordRepository.save(penaltyRecord);
//
//                                                penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
//                                                penaltyEodLogDataDto.setLogMessage(returnMessage);
//                                                penaltyEodLogDataDto.setTotalFailed(1);
//                                        }
//                                        // penalty is calculated by suming up penal rate and interest rate
//                                        BigDecimal penalRatePenalty = BigDecimal.valueOf(productResponseDto.getResponseData().getChargeAndTaxResponse().getInterestRate()).multiply(schedule.getPrincipal().subtract(schedule.getPrincipalPaid())).multiply(daysPastDue).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_DOWN).divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_DOWN); // Convert
//                                        // to daily
//                                        // rate
//
//                                        BigDecimal interestRatePenalty = penalRatePenalty.add(loan.getInterestRate().multiply(schedule.getPrincipal().subtract(schedule.getPrincipalPaid())).multiply(daysPastDue).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_DOWN).divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_DOWN)); // Convert
//                                        // to
//                                        // daily
//                                        // rate
//
//                                        BigDecimal penalty = penalRatePenalty.add(interestRatePenalty);
//
//                                        schedule.setPenalty(penalty.add(oldPenalty));
//                                        loanRepaymentScheduleRepository.save(schedule);
//
//                                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.PenaltyAccrual);
//
//                                        if (penalty.compareTo(BigDecimal.ZERO) > 0) {
//                                                // commented out for now
//                                                postPenaltyAccrualJournal(loan, penalty, accessToken, accountingEntry.get(), penaltyEodLogDataDto.getCobDate());
//
//                                                String successMessageLog = String.format("Eod Interest Accrual Service | penalty accrual processed | Loan ID: %s | Penalty Accrued: %.2f  | Days to Accrue: %s | Principal Amount: %.2f | Penalty rate %.6f | repayment schedule %s", loan.getLoanAccount(), penalty, daysPastDue, loan.getPrincipal(), penalRatePenalty.add(loan.getInterestRate()), schedule.getId());
//
//                                                EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
//                                                penaltyRecord.setLoanId(loan.getLoanId());
//                                                penaltyRecord.setRepaymentScheduleId(schedule.getId());
//                                                penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
//                                                penaltyRecord.setPenalty(penalty);
//                                                penaltyRecord.setStatus(EODStatusEnum.Successful);
//                                                penaltyRecord.setDescription(successMessageLog);
//                                                penaltyRecord.setPenaltyPrincipal(schedule.getPrincipal().subtract(schedule.getPrincipalPaid()));
//                                                penaltyRecord.setDpd(daysPastDue.intValue());
//                                                penaltyRecord.setPenalRate(BigDecimal.valueOf(productResponseDto.getResponseData().getChargeAndTaxResponse().getInterestRate() / (100 * 360)));
//
//                                                penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Successful.name());
//                                                penaltyEodLogDataDto.setLogMessage(successMessageLog);
//                                                penaltyEodLogDataDto.setTotalSuccessful(1);
//                                                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(penalty).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).repaymentScheduleId(schedule.getId().toString()).build();
//                                                penaltyEodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
//
//                                                eodPenaltyRecordRepository.save(penaltyRecord);
//                                        } else {
//                                                String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "] penal rate set to zero";
//
//                                                EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
//                                                penaltyRecord.setLoanId(loan.getLoanId());
//                                                penaltyRecord.setRepaymentScheduleId(schedule.getId());
//                                                penaltyRecord.setPenalty(BigDecimal.ZERO);
//                                                penaltyRecord.setStatus(EODStatusEnum.Failed);
//                                                penaltyRecord.setDescription(returnMessage);
//
//                                                eodPenaltyRecordRepository.save(penaltyRecord);
//
//                                                penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
//                                                penaltyEodLogDataDto.setLogMessage(returnMessage);
//                                                penaltyEodLogDataDto.setTotalFailed(1);
//                                        }
//                                }
//                        }
//                } catch (Exception ex) {
//                        String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "], exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);
//
//                        EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
//                        penaltyRecord.setLoanId(loan.getLoanId());
//                        penaltyRecord.setRepaymentScheduleId(schedule.getId());
//                        penaltyRecord.setPenalty(BigDecimal.ZERO);
//                        penaltyRecord.setStatus(EODStatusEnum.Failed);
//                        penaltyRecord.setDescription(returnMessage);
//
//                        eodPenaltyRecordRepository.save(penaltyRecord);
//
//                        penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
//                        penaltyEodLogDataDto.setLogMessage(returnMessage);
//                        penaltyEodLogDataDto.setTotalFailed(1);
//
//                }
//
//        }

        private void calculatePenalties(LoanModel loan, LoanRepaymentScheduleModel schedule,
                                        Map<UUID, ProductResponseDto> inMemoryProductCache, EODLogDataDto penaltyEodLogDataDto) {

            try {

                ProductResponseDto productResponseDto = null;

                if (inMemoryProductCache.containsKey(loan.getProductId())) {
                    productResponseDto = inMemoryProductCache.get(loan.getProductId());
                } else {
                    productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

                    inMemoryProductCache.put(loan.getProductId(), productResponseDto);
                }

                String accessToken = CommonUtil.getCurrentUserToken();

                if (productResponseDto.getResponseData().isHasPenalty()) {
                    log.info("EodActivitiesService | CALCULATING LATE PENALTIES | LOAN ID [" + schedule.getLoanId()
                            + "]"
                            + " | SCHEDULE ID [" + schedule.getId() + "]");

                    // calculate penalty
                    // get number days between grace period and now
                    // TODO: Penalty calculation (i.e. grace period) should be based on loan product
                    // configuration, this has been hardcoded for now till implementation is done on
                    // Credit factory

                    EODPenaltyRecordModel penaltyAccrualRecordModel = eodPenaltyRecordRepository
                            .findLastSuccessfulEODAccrual(loan.getLoanId())
                            .stream().findFirst().orElse(null);

                    LocalDate penaltyStartDate = schedule.getGracePeriod() != null ? schedule.getGracePeriod()
                            : schedule.getDueDate().plusDays(DEFAULT_GRACE_PERIOD_DAYS);

                    LocalDate penaltyAccrualStartDate = penaltyAccrualRecordModel != null ? penaltyAccrualRecordModel.getAccrualDate().plusDays(1)
                            : penaltyStartDate.plusDays(1);
                    //Avoid negative interest accrual

                    if (penaltyEodLogDataDto.getCobDate().isBefore(penaltyAccrualStartDate)) {
                        return;
                    }

                    BigDecimal daysPastDue = BigDecimal.valueOf(Math.max(ChronoUnit.DAYS.between(penaltyAccrualStartDate, penaltyEodLogDataDto.getCobDate()), 1));

                    BigDecimal oldPenalty = schedule.getPenalty() != null ? schedule.getPenalty() : BigDecimal.ZERO;

                    // accure penalty as sum of interest rate + penalty rate
                    if (productResponseDto.getResponseData().isHasPenalty()) {
                        // do not accure penalty if interest rate is zero
                        if (loan.getInterestRate().compareTo(BigDecimal.ZERO) == 0) {
                            String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "], interest rate on account has been zeroed";

                            EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                            penaltyRecord.setLoanId(loan.getLoanId());
                            penaltyRecord.setRepaymentScheduleId(schedule.getId());
                            penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
                            penaltyRecord.setPenalty(BigDecimal.ZERO);
                            penaltyRecord.setStatus(EODStatusEnum.Failed);
                            penaltyRecord.setDescription(returnMessage);

                            eodPenaltyRecordRepository.save(penaltyRecord);

                            penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                            penaltyEodLogDataDto.setLogMessage(returnMessage);
                            penaltyEodLogDataDto.setTotalFailed(1);
                        }
                        // penalty is calculated by suming up penal rate and interest rate
                        BigDecimal penalRatePenalty = BigDecimal.valueOf(productResponseDto.getResponseData()
                                        .getChargeAndTaxResponse().getInterestRate())
                                .multiply(schedule.getPrincipal().subtract(schedule.getPrincipalPaid()))
                                .multiply(daysPastDue)
                                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_DOWN)
                                .divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_DOWN); // Convert
                        // to daily
                        // rate

                        BigDecimal interestRatePenalty = penalRatePenalty.add(loan.getInterestRate()
                                .multiply(schedule.getPrincipal().subtract(schedule.getPrincipalPaid()))
                                .multiply(daysPastDue)
                                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_DOWN)
                                .divide(BigDecimal.valueOf(360), 2, RoundingMode.HALF_DOWN)); // Convert
                        // to
                        // daily
                        // rate

                        BigDecimal penalty = penalRatePenalty.add(interestRatePenalty);

                        schedule.setPenalty(penalty.add(oldPenalty));
                        loanRepaymentScheduleRepository.save(schedule);

                        Optional<AccountingEntryDto> accountingEntry = CommonUtil
                                .findAccountingEntryByEventName(
                                        productResponseDto.getResponseData()
                                                .getAccountingEntries(),
                                        AccountEventEnum.PenaltyAccrual);

                        if (penalty.compareTo(BigDecimal.ZERO) > 0) {
                            // commented out for now
                            postPenaltyAccrualJournal(loan, penalty, accessToken, accountingEntry.get(), penaltyEodLogDataDto.getCobDate());

                            String successMessageLog = String.format(
                                    "Eod Interest Accrual Service | penalty accrual processed | Loan ID: %s | Penalty Accrued: %.2f  | Days to Accrue: %s | Penalty rate %.6f | repayment schedule %s",
                                    loan.getLoanAccount(), penalty, daysPastDue,
                                    penalRatePenalty.add(loan.getInterestRate()),
                                    schedule.getId());

                            EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                            penaltyRecord.setLoanId(loan.getLoanId());
                            penaltyRecord.setRepaymentScheduleId(schedule.getId());
                            penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
                            penaltyRecord.setPenalty(penalty);
                            penaltyRecord.setStatus(EODStatusEnum.Successful);
                            penaltyRecord.setDescription(successMessageLog);
                            penaltyRecord.setPenaltyPrincipal(
                                    schedule.getPrincipal().subtract(schedule.getPrincipalPaid()));
                            penaltyRecord.setDpd(daysPastDue.intValue());
                            penaltyRecord.setPenalRate(BigDecimal.valueOf(productResponseDto.getResponseData()
                                    .getChargeAndTaxResponse().getInterestRate()
                                    / (100 * 360)));

                            penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Successful.name());
                            penaltyEodLogDataDto.setLogMessage(successMessageLog);
                            penaltyEodLogDataDto.setTotalSuccessful(1);
                            EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                                    .calculatedInterest(penalty)
                                    .loanAccountNumber(loan.getLoanAccount())
                                    .loanId(loan.getLoanId().toString())
                                    .repaymentScheduleId(schedule.getId().toString())
                                    .build();
                            penaltyEodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                            eodPenaltyRecordRepository.save(penaltyRecord);
                        } else {
                            String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "] penal rate set to zero";

                            EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                            penaltyRecord.setLoanId(loan.getLoanId());
                            penaltyRecord.setRepaymentScheduleId(schedule.getId());
                            penaltyRecord.setPenalty(BigDecimal.ZERO);
                            penaltyRecord.setStatus(EODStatusEnum.Failed);
                            penaltyRecord.setDescription(returnMessage);

                            eodPenaltyRecordRepository.save(penaltyRecord);

                            penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                            penaltyEodLogDataDto.setLogMessage(returnMessage);
                            penaltyEodLogDataDto.setTotalFailed(1);
                        }
                    }
                }
            } catch(Exception ex) {
                String returnMessage = "No Penalty Accrual for loan ID [" + loan.getLoanId() + "], exception thrown" + CommonUtil.getStackTraceAsString(ex , 100);

                EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                penaltyRecord.setLoanId(loan.getLoanId());
                penaltyRecord.setRepaymentScheduleId(schedule.getId());
                penaltyRecord.setPenalty(BigDecimal.ZERO);
                penaltyRecord.setStatus(EODStatusEnum.Failed);
                penaltyRecord.setDescription(returnMessage);

                eodPenaltyRecordRepository.save(penaltyRecord);

                penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                penaltyEodLogDataDto.setLogMessage(returnMessage);
                penaltyEodLogDataDto.setTotalFailed(1);

            }

        }


    @SuppressWarnings("unused")
        private PenaltyAccrualResult calculatePenaltiesPerContract(LoanModel loan, LoanRepaymentScheduleModel schedule, Map<UUID, ProductResponseDto> inMemoryProductCache, EODLogDataDto penaltyEodLogDataDto, boolean executorIsLast) {

                try {

                        ProductResponseDto productResponseDto = null;

                        if (inMemoryProductCache.containsKey(loan.getProductId())) {
                                productResponseDto = inMemoryProductCache.get(loan.getProductId());
                        } else {
                                productResponseDto = productDetails.retrieveProductDetails(loan.getProductId());

                                inMemoryProductCache.put(loan.getProductId(), productResponseDto);
                        }

                        String accessToken = CommonUtil.getCurrentUserToken();


                        if (productResponseDto.getResponseData().isHasPenalty()) {
                                log.info("EodActivitiesService | CALCULATING LATE PENALTIES | LOAN ID [" + schedule.getLoanId() + "]" + " | SCHEDULE ID [" + schedule.getId() + "]");

                                // calculate penalty
                                // get number days between grace period and now
                                // TODO: Penalty calculation (i.e. grace period) should be based on loan product
                                // configuration, this has been hardcoded for now till implementation is done on
                                // Credit factory

                                EODPenaltyRecordModel penaltyAccrualRecordModel = eodPenaltyRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId()).stream().findFirst().orElse(null);

                                LocalDate penaltyStartDate = schedule.getGracePeriod() != null ? schedule.getGracePeriod() : schedule.getDueDate().plusDays(DEFAULT_GRACE_PERIOD_DAYS);

                                LocalDate penaltyAccrualStartDate = penaltyAccrualRecordModel != null ? penaltyAccrualRecordModel.getAccrualDate().plusDays(1) : penaltyStartDate.plusDays(1);

                                //Avoid negative interest accrual
                                if (penaltyEodLogDataDto.getCobDate().isBefore(penaltyAccrualStartDate)) {
                                        return null;
                                }

                                BigDecimal daysPastDue = BigDecimal.valueOf(Math.max(ChronoUnit.DAYS.between(penaltyAccrualStartDate, penaltyEodLogDataDto.getCobDate()), 1));

                                BigDecimal oldPenalty = schedule.getPenalty() != null ? schedule.getPenalty() : BigDecimal.ZERO;

                                // accure penalty as sum of interest rate + penalty rate
                                if (productResponseDto.getResponseData().isHasPenalty() ) {


                                        // do not accure penalty if interest rate is zero
                                        if (loan.getInterestRate().compareTo(BigDecimal.ZERO) == 0 ) {
                                                String returnMessage = penaltyEodLogDataDto.getCobDate() + " No Penalty Accrual for loan ID [" + loan.getLoanId() + "], interest rate on account has been zeroed";

                                                EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                                                penaltyRecord.setLoanId(loan.getLoanId());
                                                penaltyRecord.setRepaymentScheduleId(schedule.getId());
                                                penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
                                                penaltyRecord.setPenalty(BigDecimal.ZERO);
                                                penaltyRecord.setStatus(EODStatusEnum.Failed);
                                                penaltyRecord.setDescription(returnMessage);

                                                eodPenaltyRecordRepository.save(penaltyRecord);

                                                penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                                                penaltyEodLogDataDto.setLogMessage(returnMessage);
                                                penaltyEodLogDataDto.setTotalFailed(1);

                                                logEODActivity(penaltyEodLogDataDto, executorIsLast);

                                                return null;
                                        }

                                        BigDecimal outstandingPrincipal = schedule.getPrincipal().subtract(schedule.getPrincipalPaid() != null ? schedule.getPrincipalPaid() : BigDecimal.ZERO);
                                        BigDecimal penalRatePenalty = BigDecimal.ZERO;

                                        if(loan.getCurrency().equalsIgnoreCase(DEFAULT_CURRENCY)) {
                                                totalNumberOfDays = Year.isLeap(Year.now().getValue()) ? 366 : 365;
                                        }
                                        if (loan.getPenalInterest() != null && !loan.getPenalInterest().equals("DEFAULT") && new BigDecimal(loan.getPenalInterest()).compareTo(BigDecimal.ZERO) > 0) {
                                                penalRatePenalty = penalRatePenalty.add(
                                                        loan.getInterestRate()
                                                                .add(new BigDecimal(loan.getPenalInterest()))
                                                                .multiply(outstandingPrincipal))
                                                                .multiply(daysPastDue)
                                                                .divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_DOWN)
                                                                .divide(BigDecimal.valueOf(totalNumberOfDays), 2, RoundingMode.HALF_DOWN);

                                        }else {

                                                penalRatePenalty = penalRatePenalty.add(
                                                                loan.getInterestRate()
                                                                        .add(BigDecimal.valueOf(productResponseDto.getResponseData()
                                                                                .getChargeAndTaxResponse()
                                                                                .getInterestRate())))
                                                                        .multiply(outstandingPrincipal)
                                                        .multiply(daysPastDue)
                                                        .divide(BigDecimal.valueOf(totalNumberOfDays), 10, RoundingMode.HALF_DOWN)
                                                        .setScale(2, RoundingMode.HALF_DOWN);

                                        }

                                        schedule.setPenalty(penalRatePenalty.add(oldPenalty));
                                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.PenaltyAccrual);

                                        String successMessageLog = String.format("Eod Interest Accrual Service | penalty accrual processed | Loan ID: %s | Penalty Accrued: %.2f  | Days to Accrue: %s | Principal Amount: %.2f | Penalty rate %.6f | repayment schedule %s", loan.getLoanAccount(), penalRatePenalty, daysPastDue, loan.getPrincipal(), penalRatePenalty.add(loan.getInterestRate()), schedule.getId());

                                        EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                                        penaltyRecord.setLoanId(loan.getLoanId());
                                        penaltyRecord.setRepaymentScheduleId(schedule.getId());
                                        penaltyRecord.setAccrualDate(penaltyAccrualStartDate);
                                        penaltyRecord.setPenalty(penalRatePenalty);
                                        penaltyRecord.setStatus(EODStatusEnum.Successful);
                                        penaltyRecord.setDescription("Successful penalty Accrual for loan ID [" + loan.getLoanId() + "] " + successMessageLog);
                                        penaltyRecord.setPenaltyPrincipal(schedule.getPrincipal().subtract(Optional.ofNullable(schedule.getPrincipalPaid()).orElse(BigDecimal.ZERO)));
                                        penaltyRecord.setDpd(daysPastDue.intValue());
                                        penaltyRecord.setPenalRate(BigDecimal.valueOf(productResponseDto.getResponseData().getChargeAndTaxResponse().getInterestRate() / (100 * 360)));


                                        penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Successful.name());
                                        penaltyEodLogDataDto.setLogMessage(successMessageLog);
                                        penaltyEodLogDataDto.setTotalSuccessful(1);
                                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder().calculatedInterest(penalRatePenalty).loanAccountNumber(loan.getLoanAccount()).loanId(loan.getLoanId().toString()).repaymentScheduleId(schedule.getId().toString()).build();
                                        penaltyEodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                        if (penalRatePenalty.compareTo(BigDecimal.ZERO) > 0) {

                                                return PenaltyAccrualResult.builder().eodPenaltyRecordModel(penaltyRecord).loanRepaymentScheduleModel(schedule).penaltyAccrualAmount(penalRatePenalty).eodLogDataDto(penaltyEodLogDataDto).build();

                                        }
                                }
                        } else {
                                String returnMessage = penaltyEodLogDataDto.getCobDate() + " No Penalty Accrual for loan ID [" + loan.getLoanId() + "] penal rate set to zero";

                                EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                                penaltyRecord.setLoanId(loan.getLoanId());
                                penaltyRecord.setRepaymentScheduleId(schedule.getId());
                                penaltyRecord.setPenalty(BigDecimal.ZERO);
                                penaltyRecord.setStatus(EODStatusEnum.Failed);
                                penaltyRecord.setDescription(returnMessage);

                                eodPenaltyRecordRepository.save(penaltyRecord);

                                penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                                penaltyEodLogDataDto.setLogMessage(returnMessage);
                                penaltyEodLogDataDto.setTotalFailed(1);

                                logEODActivity(penaltyEodLogDataDto, executorIsLast);


                                return null;
                        }
                } catch (Exception ex) {
                        String returnMessage = penaltyEodLogDataDto.getCobDate() +  " No Penalty Accrual for loan ID [" + loan.getLoanId() + "], exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);

                        EODPenaltyRecordModel penaltyRecord = new EODPenaltyRecordModel();
                        penaltyRecord.setLoanId(loan.getLoanId());
                        penaltyRecord.setRepaymentScheduleId(schedule.getId());
                        penaltyRecord.setPenalty(BigDecimal.ZERO);
                        penaltyRecord.setStatus(EODStatusEnum.Failed);
                        penaltyRecord.setDescription(returnMessage);

                        eodPenaltyRecordRepository.save(penaltyRecord);

                        penaltyEodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                        penaltyEodLogDataDto.setLogMessage(returnMessage);
                        penaltyEodLogDataDto.setTotalFailed(1);

                        logEODActivity(penaltyEodLogDataDto, executorIsLast);

                        return null;
                }

                return null;
        }

//        private void postPenaltyAccrualJournal(LoanModel loan, BigDecimal penalty, String accessToken,
//                                               AccountingEntryDto accountingEntry, LocalDate cobDate) {
//
//                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
//                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();
//
//                try {
//
//                        accountingEntry.getAccountingEntryLedgers().forEach(ledger -> {
//                                if (ledger.getType().equalsIgnoreCase("DEBIT")) {
//                                        DebitEntries debitEntry = DebitEntries.builder().debitAccountNumber(ledger.getAccountNumber()).debitNarration("Penalty Accrual - Loan " + loan.getProductName() + " - Loan Ref " + loan.getLoanAccount()).debitAmount(roundBigDecimalAmount(penalty)).build();
//
//                                        debitEntries.add(debitEntry);
//                                } else {
//                                        CreditEntries creditEntry = CreditEntries.builder().creditAccountNumber(ledger.getAccountNumber()).creditNarration("Penalty Accrual - Loan " + loan.getProductName() + " - Loan Ref " + loan.getLoanAccount()).creditAmount(roundBigDecimalAmount(penalty)).build();
//
//                                        creditEntries.add(creditEntry);
//                                }
//                        });
//
//                        TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder().requestId(UUID.randomUUID().toString()).initiatedBy(SYSTEM_NAME).approvedBy(SYSTEM_NAME).transactionCategory(TRANSACTION_CATEGORY).loanContractId(loan.getLoanId().toString()).transactionSource(TRANSACTION_SOURCE).transactionSubSource(TRANSACTION_SUBSOURCE).initiatedByBranchCode(loan.getInitiatorBranch()).approvedByBranchCode(loan.getReviewerBranch()).thirdPartySource(SYSTEM_NAME).currencyCode(loan.getCurrency()).approvedDate(getUTCDateTimeStampAt2AM()).initiatedDate(getUTCDateTimeStampAt2AM()).valueDate(String.valueOf(cobDate)).loanContractId(loan.getLoanAccount()).isFuture(false).isCrossCurrency(false).channelId(CHANNEL_ID).creditEntries(creditEntries).debitEntries(debitEntries).build();
//
//                        JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
//                        log.info("EodActivitiesService | Penalty accrual journal posted | ", response);
//
//                } catch (Exception e) {
//                        log.error("EodActivitiesService | Error processing penalty accrual | " + penalty + " ", e);
//
//                        throw e;
//                }
//        }

    private void postPenaltyAccrualJournal(LoanModel loan, BigDecimal penalty, String accessToken,
                                           AccountingEntryDto accountingEntry, LocalDate cobDate) {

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
                    .transactionCategory(TRANSACTION_CATEGORY_SYSTEM)
                    .loanContractId(loan.getLoanId().toString())
                    .transactionSource(TRANSACTION_SOURCE)
                    .transactionSubSource(TRANSACTION_SUBSOURCE)
                    .initiatedByBranchCode(loan.getInitiatorBranch())
                    .approvedByBranchCode(loan.getReviewerBranch())
                    .thirdPartySource(SYSTEM_NAME)
                    .currencyCode(loan.getCurrency())
                    .approvedDate(getUTCDateTimeStampAt2AM())
                    .initiatedDate(getUTCDateTimeStampAt2AM())
                    .valueDate(String.valueOf(cobDate))
                    .loanContractId(loan.getLoanAccount())
                    .isFuture(false)
                    .isCrossCurrency(false)
                    .channelId(CHANNEL_ID)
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

    private JournalResponseStatus postPenaltyAccrualJournalForProduct(ProductResponseDto productResponseDto, BigDecimal penaltyForProduct, LocalDate cobDate) {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

                try {
                        Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(productResponseDto.getResponseData().getAccountingEntries(), AccountEventEnum.PenaltyAccrual);

                        if (accountingEntry.isPresent()) {
                                accountingEntry.get().getAccountingEntryLedgers().forEach(ledger -> {
                                        if (ledger.getType().equalsIgnoreCase("DEBIT")) {
                                                DebitEntries debitEntry = DebitEntries.builder().debitAccountNumber(ledger.getAccountNumber()).debitNarration("Penalty Accrual - Loan Product " + productResponseDto.getResponseData().getName()).debitAmount(roundBigDecimalAmount(penaltyForProduct)).build();

                                                debitEntries.add(debitEntry);
                                        } else {
                                                CreditEntries creditEntry = CreditEntries.builder().creditAccountNumber(ledger.getAccountNumber()).creditNarration("Penalty Accrual - Loan Product " + productResponseDto.getResponseData().getName()).creditAmount(roundBigDecimalAmount(penaltyForProduct)).build();

                                                creditEntries.add(creditEntry);
                                        }
                                });

                                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder().requestId(UUID.randomUUID().toString()).initiatedBy(SYSTEM_NAME).approvedBy(SYSTEM_NAME).transactionCategory(TRANSACTION_CATEGORY)
                                        // .loanContractId(loan.getLoanId().toString())
                                        .transactionSource(TRANSACTION_SOURCE).transactionSubSource(TRANSACTION_SUBSOURCE).initiatedByBranchCode("HQ").approvedByBranchCode("HQ").thirdPartySource(SYSTEM_NAME).currencyCode(productResponseDto.getResponseData().getCurrency()).approvedDate(getUTCDateTimeStampAt2AM()).initiatedDate(getUTCDateTimeStampAt2AM()).valueDate(String.valueOf(cobDate))
                                        // .loanContractId(loan.getLoanAccount())
                                        .isFuture(false).isCrossCurrency(false).channelId(CHANNEL_ID).creditEntries(creditEntries).debitEntries(debitEntries).build();

                                JournalResponseStatus response = loanDisbursementService.postJournalEntry(transactionJournalDto);
                                log.info("EodActivitiesService | Penalty accrual journal posted | ", response);

                                return response;
                        }
                } catch (Exception e) {
                        log.error("EodActivitiesService | Error processing penalty accrual | " + penaltyForProduct + " ", e);

                        throw e;
                }
                return null;
        }

        public void updateLoanScheduleStartDates(LoanModel loan, List<LoanRepaymentScheduleModel> loanRepaymentSchedules) {

                try {
                        int index = 0;

                        for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedules) {
                                if (index == 0) {
                                        if (loan.getDisburseDate() != null) {
                                                schedule.setScheduleStartDate(loan.getDisburseDate().toLocalDateTime().toLocalDate());
                                        } else {
                                                int daysCount = 0;
                                                if (loan.getRepaymentFrequency().equals(LoanRepaymentFrequency.CUSTOM)) {
                                                        daysCount = loan.getCustomTenor() * CommonUtil.getCustomPeriodInDays(loan.getCustomTenorDuration());
                                                } else {
                                                        daysCount = CommonUtil.getLoanTenorInDays(loan.getTenorPeriod());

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

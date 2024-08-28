package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.management.AccountUpdateRequestDto;
import com.bazaratech.seabaas.client.account.management.AccountUpdateResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.eod.EndofCycleNotification.EODActivityEndNotificationClient;
import com.bazaratech.seabaas.client.eod.ActivityLogging.EODActivityLoggingClient;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.*;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.LoanAccrualException;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.services.model.AccrualTransactionProcessingResult;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
public class EODInterestAccrualService {

        private static final Logger log = LoggerFactory.getLogger(EODInterestAccrualService.class);
        public static final double ACCRUAL_FLOOR_THRESHOLD = 0.004;

        private final EODAccrualRecordRepository eodAccrualRecordRepository;
        private final LoanRepository loanRepository;
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final ObjectMapper objectMapper;
        private JournalResponseStatus journalResponseStatus;
        private final LoanDisbursementService loanDisbursementService;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;
        private final EODActivityLoggingClient eodActivityLoggingClient;
        private final EODActivityEndNotificationClient eoDActivityEndNotificationClient;

        @Autowired
        @Qualifier("eodAsyncExecutor")
        private AsyncTaskExecutor eodAsyncExecutor;

        public EODInterestAccrualService(EODAccrualRecordRepository eodAccrualRecordRepository,
                                         LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                                         RetrieveProductCreditFactoryDetails productDetails,
                                         ObjectMapper objectMapper, LoanDisbursementService loanDisbursementService,
                                         AccountRetrieverClient accountRetrieverClient,
                                         AccountManagementClient accountManagementClient,
                                         EODActivityEndNotificationClient eoDActivityEndNotificationClient,
                                         EODActivityLoggingClient eodActivityLoggingClient) {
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
        }


        public void processInterestAccrualForDisbursedLoans(List<LoanModel> disbursedLoans,
                                                            EODRunTriggerDto eodRunTriggerDto, Map<UUID, ProductResponseDto> inMemoryProductCache) {

                try {

                        String token = CommonUtil.getCurrentUserToken();

                        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                                disbursedLoans.size(), EOD_CUSTOMER_LOAN_ACCRUALS);

                        log.info("EodActivitiesService | LOANS DUE FOR ACCRUAL | COUNT [{}]", disbursedLoans.size());

                        // Create a list to hold all CompletableFutures
                        List<CompletableFuture<Void>> futures = new ArrayList<>();

                        final int[] count = {0};
                        final boolean[] executorIsLast = {false};
                  
                        for(LoanModel loan : disbursedLoans) {
                                CompletableFuture<Void> future = eodAsyncExecutor.submitCompletable(() -> {


                                        EODLogDataDto eodLogDataDto = new EODLogDataDto();

                                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                        try {

                                                if (count[0] == disbursedLoans.size() - 1) {
                                                        executorIsLast[0] = true;
                                                }

                                                eodLogDataDto = calculateInterestAccrued(loan, executorIsLast[0], eodLogDataDto, token, inMemoryProductCache);


                                                eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                                                eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                                logEODActivity(eodLogDataDto, executorIsLast[0]);

                                                // Run notification if Activity has ended 
                                                if(executorIsLast){
                                                        EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
                                                                .ActivityRunId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .Status(true)
                                                                .CurrentlyRunningEoCId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .CycleId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .BranchCode(eodRunTriggerDtoAccrual.getBranchCode())
                                                                .BranchName(eodRunTriggerDtoAccrual.getBranchName())
                                                                .build();
                                                        eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);  
                                                }


                                        } catch (Exception e) {

                                                log.error("Error executing EODInterestAccrualService | Error processing accrual for loan %s | {} | {}", loan.getLoanAccount(), CommonUtil.getStackTraceAsString(e, 4));

                                                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                                                        .loanAccountNumber(loan.getLoanAccount())
                                                        .loanId(loan.getLoanId().toString())
                                                        .reasonForFailure(String.format("Error processing accrual for loan %s | %s", loan.getLoanAccount(),
                                                                CommonUtil.getStackTraceAsString(e, 4)))
                                                        .build();
                                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                                eodLogDataDto.setTotalFailed(1);
                                                eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                                                eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                                logEODActivity(eodLogDataDto, executorIsLast[0]);

                                                // Run notification if Activity has ended 
                                                if(executorIsLast){
                                                        EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
                                                                .ActivityRunId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .Status(true)
                                                                .CurrentlyRunningEoCId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .CycleId(eodRunTriggerDtoAccrual.getEocRunId())
                                                                .BranchCode(eodRunTriggerDtoAccrual.getBranchCode())
                                                                .BranchName(eodRunTriggerDtoAccrual.getBranchName())
                                                                .build();
                                                        eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);  
                                                }


                                        }

                                        count[0] += 1;
                               });
                               futures.add(future);

                        }

                        // Wait for all futures to complete
                        CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

                        allOf.join();  // This will block until all futures are complete

                        log.info("executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | all loan accruals have been processed");

                } catch(Exception ex) {
                        log.error("Error executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | {}", ex.getMessage());
                }

        }

        public EODLogDataDto calculateInterestAccrued(LoanModel loan, Boolean executorIsLast, EODLogDataDto eodLogDataDto, String accessToken, Map<UUID, ProductResponseDto> inMemoryProductCache) {

                StringBuilder eodMessage = new StringBuilder();
                String eodStatus = null;

                BigDecimal accrueInterest = BigDecimal.ZERO;

                LoanRepaymentScheduleModel dueRepayment = null;

                AccrualTransactionProcessingResult txnJournalProcessingResult = null;

                ProductResponseDto productResponseDto = null;
                try {

                        // calculate interest accured for the day
                        log.info("EodActivitiesService | calculating Interest accrued for loan | Loan ID: {}",
                                        loan.getLoanId());

                        EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId())
                                .stream().findFirst().orElse(null);

                        /*
                                Start accruals based on the following
                                - Last successful EOD run date
                                - Last successful accrual date
                                - If not available use the loan disbursement
                         */
                        LocalDate accrualStartDate = loan.getLastEodDate() != null ? loan.getLastEodDate() :
                                                        accrualRecordModel != null ? accrualRecordModel.getAccrualDate() : loan.getDisburseDate().toLocalDateTime().toLocalDate();

                        LocalDate accrualDate = LocalDate.now();

                        Long daysToAccrue = Math.max(ChronoUnit.DAYS.between(accrualStartDate,
                                accrualDate), 1);


                        // EOD accrual already successfully processed no need to run again...
                        if(accrualRecordModel != null && accrualDate.equals(accrualRecordModel.getAccrualDate())) {
                                eodStatus = EODStatusEnum.Successful.name();
                                eodMessage.append(String.format(
                                        "\nEodActivitiesService | Skipping | Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));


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

                        //Get all repayment schedules
                        List<LoanRepaymentScheduleModel> loanRepaymentSchedules = loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loan.getLoanId());

                        // check if loan is paid off
                        LoanRepaymentScheduleModel lastSchedule = !loanRepaymentSchedules.isEmpty() ? loanRepaymentSchedules.get(loanRepaymentSchedules.size()-1) : null;


                        Map<Long, LoanRepaymentScheduleModel> repaymentSchedulesForAccrual = new HashMap<>();
                        Boolean accrueOnLastScheule = false;

                        if (lastSchedule != null && lastSchedule.getPaymentStatus() == LoanRepaymentStatus.PAID) {

                                closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());

                                EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                                        .loanAccountNumber(loan.getLoanAccount())
                                        .loanId(loan.getLoanId().toString())
                                        .repaymentScheduleId(lastSchedule.getId().toString())
                                        .build();
                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                eodLogDataDto.setLogMessage(String.format(
                                        "EodActivitiesService | Skipping |  Fully paid off schedule id:%s, Loan id %s",
                                        lastSchedule.getId(), loan.getLoanAccount()));
                                eodLogDataDto.setActivityStatus(eodStatus);
                                eodLogDataDto.setTotalSuccessful(1);


                                log.info("EodActivitiesService | skipped : {} | Loan fully paid off",
                                        loan.getLoanId());

                        } else if (lastSchedule == null) {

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

                        }

                        //Loan is still within maturity
                        else if(accrualDate.isBefore(lastSchedule.getDueDate()) || accrualDate.isEqual(lastSchedule.getDueDate())) {
                                
                                //check if loan is a bullet repayment type
                                if(loan.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)){
                                        switch(loan.getBulletType()) {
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


                                //Check for sole repayment schedules
                                LoanRepaymentScheduleModel soleRepaymentSchedule = loanRepaymentSchedules.stream()
                                        .filter(repaymentSchedule -> !LoanRepaymentStatus.PAID.equals(repaymentSchedule.getPaymentStatus()) &&
                                                accrualStartDate.isBefore(repaymentSchedule.getDueDate()) && accrualDate.isBefore(repaymentSchedule.getDueDate()))
                                        .findFirst().orElse(null);

                                if(soleRepaymentSchedule != null && !accrueOnLastScheule) {
                                        repaymentSchedulesForAccrual.put(daysToAccrue, soleRepaymentSchedule);
                                } else if(accrueOnLastScheule) {
                                        repaymentSchedulesForAccrual.put(daysToAccrue, lastSchedule);
                                } else {
                                        //Check for repayment schedules due for accrual with overlap to the next schedule
                                        LoanRepaymentScheduleModel inBetweenRepaymentSchedule = loanRepaymentSchedules.stream()
                                                .filter(repaymentSchedule -> !LoanRepaymentStatus.PAID.equals(repaymentSchedule.getPaymentStatus()) &&
                                                        accrualStartDate.isBefore(repaymentSchedule.getDueDate()) && accrualDate.isAfter(repaymentSchedule.getDueDate()))
                                                .findFirst().orElse(null);

                                        if(inBetweenRepaymentSchedule != null) {
                                                Long preDaysToAccrue =  Math.max(ChronoUnit.DAYS.between(accrualStartDate,
                                                        inBetweenRepaymentSchedule.getDueDate()), 1);

                                                repaymentSchedulesForAccrual.put(preDaysToAccrue, inBetweenRepaymentSchedule);

                                                int index = loanRepaymentSchedules.indexOf(inBetweenRepaymentSchedule);

                                                if(loanRepaymentSchedules.size() - 1 > index) {
                                                        LoanRepaymentScheduleModel postDaysRepaymentSchedule = loanRepaymentSchedules.get(index + 1);

                                                        Long postDaysToAccrue =  Math.max(ChronoUnit.DAYS.between(postDaysRepaymentSchedule.getDueDate(),
                                                                postDaysRepaymentSchedule.getDueDate()), 1);

                                                        repaymentSchedulesForAccrual.put(postDaysToAccrue, postDaysRepaymentSchedule);
                                                }
                                        }
                                }
                        } else { //Loan has gone beyond maturity
                                repaymentSchedulesForAccrual.put(daysToAccrue, lastSchedule);
                        }


                    for (Map.Entry<Long, LoanRepaymentScheduleModel> repaymentScheduleForAccrual : repaymentSchedulesForAccrual.entrySet()) {
                        EffectiveLoanDetailsDto effectiveLoanDetails = LoanRepaymentScheduleService
                                .getEffectiveLoanDetails(loan, false);

                        long daysToAccrueFor = repaymentScheduleForAccrual.getKey();

                        dueRepayment = repaymentScheduleForAccrual.getValue();

                        BigDecimal principalAmountToAccrueFor = loan.getDisburseAmount() != null ? loan.getDisburseAmount() : loan.getPrincipal();

                        switch (loan.getRepaymentFrequency()) {
                            case DAILY:
                                accrueInterest = effectiveLoanDetails.getPeriodRate()
                                        .multiply(principalAmountToAccrueFor);
                                break;
                            case WEEKLY:
                                accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                        .multiply(principalAmountToAccrueFor))
                                        .divide(BigDecimal.valueOf(
                                                        CommonUtil.DAYS_IN_WEEK), CommonUtil.DECIMAL_RESOLUTION,
                                                RoundingMode.HALF_EVEN)
                                        .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                break;
                            case MONTHLY:
                                accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                        .multiply(principalAmountToAccrueFor))
                                        .divide(BigDecimal.valueOf(
                                                        CommonUtil.DAYS_IN_MONTH), CommonUtil.DECIMAL_RESOLUTION,
                                                RoundingMode.HALF_EVEN)
                                        .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                break;
                            case QUARTERLY:
                                accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                        .multiply(principalAmountToAccrueFor))
                                        .divide(BigDecimal.valueOf(
                                                        CommonUtil.MONTHS_IN_QUARTER), CommonUtil.DECIMAL_RESOLUTION,
                                                RoundingMode.HALF_EVEN)
                                        .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                break;

                            case BI_ANNUALLY:
                                accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                        .multiply(principalAmountToAccrueFor))
                                        .divide(BigDecimal.valueOf(
                                                        CommonUtil.MONTHS_IN_HALF_YEAR), CommonUtil.DECIMAL_RESOLUTION,
                                                RoundingMode.HALF_EVEN)
                                        .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                break;
                            case ANNUALLY:
                                accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                        .multiply(principalAmountToAccrueFor))
                                        .divide(BigDecimal.valueOf(
                                                        CommonUtil.MONTHS_IN_YEAR), CommonUtil.DECIMAL_RESOLUTION,
                                                RoundingMode.HALF_EVEN)
                                        .multiply(BigDecimal.valueOf(daysToAccrueFor));

                                break;

                            case CUSTOM:

                                accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                        .multiply(principalAmountToAccrueFor))
                                        .divide(BigDecimal.valueOf((long) CommonUtil
                                                        .convertCustomTenorToDays(
                                                                loan.getCustomTenorDuration())
                                                        * loan.getCustomTenor()), CommonUtil.DECIMAL_RESOLUTION,
                                                RoundingMode.HALF_EVEN)
                                        .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                break;
                        }


                        BigDecimal interestAccruedToBePosted = accrueInterest;

                        log.info("EodActivitiesService | calculated Interest accrued for loan | Loan ID: {} | Interest [{}] | Accrued [{}]",
                                loan.getLoanId(), accrueInterest, interestAccruedToBePosted);

                        // get loan product accounting entry detail - let's cache this for efficiency shouldn't have to fetch for every call
                        if(inMemoryProductCache.containsKey(loan.getProductId())) {
                                productResponseDto = inMemoryProductCache.get(loan.getProductId());
                        } else {
                                productResponseDto = productDetails.retrieveProductDetails(
                                        loan.getProductId());

                                inMemoryProductCache.put(loan.getProductId(), productResponseDto);
                        }

                        if (accrueInterest.compareTo(BigDecimal.valueOf(ACCRUAL_FLOOR_THRESHOLD)) > 0) {
                                txnJournalProcessingResult = postInterestAccrual(loan, interestAccruedToBePosted, productResponseDto);
                        }

                        EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                        eodAccrualRecord.setLoanId(loan.getLoanId());
                        eodAccrualRecord.setRepaymentScheduleId(dueRepayment.getId());
                        eodAccrualRecord.setAccrualDate(LocalDate.now());
                        eodAccrualRecord.setAmount(interestAccruedToBePosted);
                        eodAccrualRecord.setStatus(EODStatusEnum.Successful);
                        eodAccrualRecord.setDescription("Interest Accrual for loan ID [" + loan.getLoanId() + "]");
                        eodAccrualRecordRepository.save(eodAccrualRecord);

                        eodLogDataDto.setActivityStatus(eodStatus);
                        eodLogDataDto.setLogMessage(eodMessage.append(String.format("\nEodActivitiesService | accrual processed | Loan ID: %s | Interest Accrued: %.2f | Days to Accrue: %s | Principal Amount %.2f | Interest rate %.6f | repayment schedule %s",
                                loan.getLoanAccount(), interestAccruedToBePosted, daysToAccrueFor, principalAmountToAccrueFor, loan.getInterestRate(),  dueRepayment.getId())).toString());
                        eodLogDataDto.setTotalSuccessful(1);
                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                                .calculatedInterest(interestAccruedToBePosted)
                                .loanAccountNumber(loan.getLoanAccount())
                                .loanId(loan.getLoanId().toString())
                                .amountToAccrue(accrueInterest)
                                .interestAccrualLedgerCode(txnJournalProcessingResult != null
                                        ? txnJournalProcessingResult
                                        .getDebitEntries().stream()
                                        .map(DebitEntries::getDebitAccountNumber)
                                        .collect(Collectors
                                                .joining(", "))
                                        : "")
                                .repaymentScheduleId(dueRepayment.getId().toString())
                                .build();
                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                        //Capture last successful accrual run date
                        loan.setLastEodDate(LocalDate.now());
                        loanRepository.save(loan);

                        dueRepayment.setInterestAccrued(accrueInterest);
                        loanRepaymentScheduleRepository.save(dueRepayment);


                    }

                } catch (Exception e) {
                        log.error("Error accruing loans", e);

                        log.error(
                                "EodActivitiesService | Error processsing interest accrual for loan ID ["
                                        + loan.getLoanId() + "]",
                                e);

                        EODAccrualRecordModel eodAccrualRecord = new EODAccrualRecordModel();
                        eodAccrualRecord.setLoanId(loan.getLoanId());
                        if(dueRepayment != null) {
                                eodAccrualRecord.setRepaymentScheduleId(dueRepayment.getId());
                        }
                        eodAccrualRecord.setAccrualDate(LocalDate.now());
                        eodAccrualRecord.setAmount(accrueInterest);
                        eodAccrualRecord.setStatus(EODStatusEnum.Failed);
                        eodAccrualRecord.setDescription(
                                "Failed to accrue interest for loan ID [" + loan.getLoanId() + "]"
                                        + CommonUtil.getStackTraceAsString(e, 4));
                        eodAccrualRecordRepository.save(eodAccrualRecord);

                        eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                        eodLogDataDto.setLogMessage(eodMessage.append(String.format(
                                "EodActivitiesService | accrual processing failed | interest %.2f, on due repayment :%s on loan :%s on loan product :%s",
                                accrueInterest, dueRepayment != null ? dueRepayment.getId() : "", loan.getLoanAccount(),
                                productResponseDto != null ? productResponseDto.getResponseData().getName() : "")).toString());
                        eodLogDataDto.setTotalFailed(1);

                        EODAccrualLogObjectDto eodLogObjectDto = EODAccrualLogObjectDto.builder()
                                .calculatedInterest(accrueInterest)
                                .loanAccountNumber(loan.getLoanAccount())
                                .loanId(loan.getLoanId().toString())
                                .amountToAccrue(accrueInterest)
                                .interestAccrualLedgerCode(txnJournalProcessingResult != null
                                        ? txnJournalProcessingResult
                                        .getDebitEntries().stream()
                                        .map(DebitEntries::getDebitAccountNumber)
                                        .collect(Collectors
                                                .joining(", "))
                                        : "")
                                .reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanAccount() + "]" + " On loan product: " +
                                         CommonUtil.getStackTraceAsString(e, 4))
                                .build();

                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                        eodLogDataDto.setHasActivityRunEnded(executorIsLast);
                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        loanRepository.save(loan);

                }

                return eodLogDataDto;

        }

        /////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

        public EODLogDataDto initializeEODActivityLogging(EODRunTriggerDto eodRunTriggerDto,
                        int totalCount, String activityName) {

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

                eodLogDataDtoTemplate.setActivityId(UUID.randomUUID().toString());
                eodLogDataDtoTemplate.setActivityName(activityName);

                // Log EOD session start
                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                eodLogDataDto.setActivityStatus("Initiated");
                eodLogDataDto.setLogMessage(String.format("Initiated %s EOD Process", activityName));
                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                logEODActivity(eodLogDataDto, false);

                return eodLogDataDtoTemplate;

        }

        public void logEODActivity(EODLogDataDto eodLogDataDto, boolean hasEocRunEnded) {

                try {
                        EODLogDto eodLogDto = new EODLogDto();

                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        eodLogDto.setLogData(List.of(eodLogDataDto));

                        eodActivityLoggingClient.logEODActivity(eodLogDto);

                        log.info("logging EOC accrual activity {}", eodLogDto.toString());

                       
                        // Run notification if Activity has ended 
                        if(hasEocRunEnded){
                                EODEndNotificationDto eodEndNotificationDto = EODEndNotificationDto.builder()
                                        .ActivityRunId(eodLogDataDto.getEocRunId())
                                        .Status(true)
                                        .CurrentlyRunningEoCId(eodLogDataDto.getEocRunId())
                                        .CycleId(eodLogDataDto.getEocRunId())
                                        .BranchCode(eodLogDataDto.getBranchCode())
                                        .BranchName(eodLogDataDto.getBranchName())
                                        .build();
                                eoDActivityEndNotificationClient.logEODEndActivityNotification(eodEndNotificationDto);  
                        }
                        

                } catch (Exception ex) {
                        log.info("Error logging EOC accrual activity {}", ex.getMessage());
                }

        }

        private AccrualTransactionProcessingResult postInterestAccrual(LoanModel loan,
                                                                       BigDecimal interestAccrued, ProductResponseDto productResponseDto) throws Exception {

                List<CreditEntries> creditEntries = new ArrayList<>();
                List<DebitEntries> debitEntries = new ArrayList<>();


                log.info("EodActivitiesService | productResponseDto | {}",
                                objectMapper.writeValueAsString(productResponseDto.getResponseData()));

                Optional<AccountingEntryDto> accountingEntry = CommonUtil.findAccountingEntryByEventName(
                                productResponseDto.getResponseData().getAccountingEntry(),
                                AccountEventEnum.InterestAccrual);

                if (!accountingEntry.isPresent()) {
                        log.error("EodActivitiesService | No accounting entry found for interest accrual | Loan ID: {}",
                                        loan.getLoanId());

                        throw new LoanAccrualException(String.format("Interest Accrual failed - No accounting entries found for interest accrual: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));

                }

                accountingEntry.get().getAccountingEntryLedgers()
                                //Filter for empty ledgers
                                .stream().filter(ledger -> StringUtils.isNotBlank(ledger.getAccountNumber()))
                                .forEach(ledger -> {
                        if (ledger.getType().equalsIgnoreCase("Debit")) {
                                DebitEntries debitEntry = DebitEntries.builder()
                                                .debitAccountNumber(ledger.getAccountNumber())
                                                .debitNarration(String.format("Interest Accrual - Loan Product: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()))
                                                .debitAmount(interestAccrued)
                                                .build();

                                debitEntries.add(debitEntry);
                        } else {
                                CreditEntries creditEntry = CreditEntries.builder()
                                                .creditAccountNumber(ledger.getAccountNumber())
                                                .creditNarration(String.format("Interest Accrual - Loan Product: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()))
                                                .creditAmount(interestAccrued)
                                                .build();

                                creditEntries.add(creditEntry);
                        }

                });

                //Validate correctness of ledger entries
                if(debitEntries.isEmpty() ) { //The debit entries for the ledger have to be populated

                     throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual receivable ledger is missing - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));

                } else if(creditEntries.isEmpty()) { //The credit entries for the ledger have to be populated

                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - accrual revenue ledger is missing - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));

                } else if(debitEntries.size() != creditEntries.size()) { //The number of debit and credit entries have to be the same
                        throw new LoanAccrualException(String.format("Interest Accrual failed - Loan Product: %s - mismatch number of debit ledgers are not equal to number of credit ledgers - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()));
                }

                TransactionJournalDto transactionJournalDto = TransactionJournalDto.builder()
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
                journalResponseStatus = loanDisbursementService.postJournalEntry(transactionJournalDto);
                log.info("EodActivitiesService | Interest accured journal posted | {}",
                                journalResponseStatus.getJournal_response_body());

                return new AccrualTransactionProcessingResult(transactionJournalDto, journalResponseStatus, debitEntries, creditEntries);

        }

        private void closePaidOffLoans(UUID loanId, String loanAccount) {

                try {
                        String accessToken = CommonUtil.getCurrentUserToken();

                        LoanModel loan = loanRepository.findById(loanId).get();
                        loan.setStatus(LoanStatus.CLOSED_PAID_OFF);
                        loanRepository.save(loan);

                        // get loan accountUUID from loan account number
                        ResponseEntity<AccountRetrieverResponseDto> accountDetails = accountRetrieverClient
                                        .fetchAccountDetails(loanAccount,
                                                        CommonUtil.prependBearerToAccessToken(accessToken));

                        log.info("Close paid off loan | Account Details: {}",
                                        objectMapper.writeValueAsString(accountDetails));

                        AccountRetrieverResponseDto.AccountValue account = accountDetails.getBody().getValue();

                        if (account == null) {
                               // throw new NotFoundException("Account not found");

                                log.warn("Close paid off loan | error | loan account {} not found for closure", loanAccount);
                        }

                        if("000".equals(account.getFreezeCode())) {

                                UUID accountUUID = accountDetails.getBody().getValue().getAccountUUID();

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
                        }


                } catch (Exception e) {
                        log.error("EodActivitiesService | close paid off loan | Error setting account status to close : {}",
                                        e.getMessage());
                }

        }

        public List<EODAccrualRecordModel> getRecords() {
                return eodAccrualRecordRepository.findAll();
        }

}

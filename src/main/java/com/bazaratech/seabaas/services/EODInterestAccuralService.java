package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.management.AccountManagementClient;
import com.bazaratech.seabaas.client.account.management.AccountUpdateRequestDto;
import com.bazaratech.seabaas.client.account.management.AccountUpdateResponseDto;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.eod.EODActivityLoggingClient;
import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.*;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.TransactionJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.SneakyThrows;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
public class EODInterestAccuralService {

        private static final Logger log = LoggerFactory.getLogger(EODInterestAccuralService.class);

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

        public EODInterestAccuralService(EODAccrualRecordRepository eodAccrualRecordRepository,
                                         LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,

                                         RetrieveProductCreditFactoryDetails productDetails,
                                         ObjectMapper objectMapper, LoanDisbursementService loanDisbursementService,
                                         AccountRetrieverClient accountRetrieverClient,
                                         AccountManagementClient accountManagementClient,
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
        }

        public void processInterestAccrualForDisbursedLoans(List<LoanModel> disbursedLoans,
                                                            EODRunTriggerDto eodRunTriggerDto) {

                try {

                        String token = CommonUtil.getCurrentUserToken();

                        EODLogDataDto eodLogDataDtoTemplate = initializeEODActivityLogging(eodRunTriggerDto,
                                disbursedLoans.size(), EOD_CUSTOMER_LOAN_ACCURALS);

                        log.info("EodActivitiesService | LOANS DUE FOR ACCURAL | COUNT [{}]", disbursedLoans.size());

                        final int[] count = {0};
                        final Boolean[] executorIsLast = {false};

                        disbursedLoans.parallelStream().forEach(loan -> {

                                EODLogDataDto eodLogDataDto = new EODLogDataDto();

                                BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                try {

                                        if (count[0] == disbursedLoans.size() - 1) {
                                                executorIsLast[0] = true;
                                        }

                                        eodLogDataDto = calculateInterestAccrued(loan, executorIsLast[0], eodLogDataDto, token);


                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                        logEODActivity(eodLogDataDto);

                                } catch (Exception e) {

                                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .reasonForFailure(String.format("Error processing accrual for loan %s | %s", loan.getLoanId(),
                                                        CommonUtil.getStackTraceAsString(e,  4)))
                                                .build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                        eodLogDataDto.setTotalFailed(1);
                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                        logEODActivity(eodLogDataDto);

                                }

                                count[0] += 1;

                        });
                } catch(Exception ex) {
                        log.error("Error executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans | {}", ex.getMessage());
                }

        }

        public EODLogDataDto calculateInterestAccrued(LoanModel loan, Boolean executorIsLast, EODLogDataDto eodLogDataDto, String accessToken) {

                StringBuilder eodMessage = new StringBuilder();
                final String[] eodStatus = { null };

                final BigDecimal[] accrueInterest = { BigDecimal.ZERO };

                final LoanRepaymentScheduleModel[] dueRepayment = {null};

                final Pair<List<DebitEntries>, List<CreditEntries>>[] accountingEntries = new Pair[]{null};

                try {

                        // calculate interest accured for the day
                        log.info("EodActivitiesService | calculating Interest accrued for loan | Loan ID: {}",
                                        loan.getLoanId());

                        EODAccrualRecordModel accrualRecordModel = eodAccrualRecordRepository.findLastSuccessfulEODAccrual(loan.getLoanId())
                                .stream().findFirst().orElse(null);

                        LocalDate accrualStartDate = accrualRecordModel != null ? accrualRecordModel.getAccrualDate() : loan.getDisburseDate().toLocalDateTime().toLocalDate();

                        //LocalDateTime accrualStartDateTime = accrualStartDate.plusDays(1).atStartOfDay();

                        LocalDate accrualDate = LocalDate.now();

                        //LocalDateTime accrualDateTime = accrualDate.atStartOfDay();

                        Long daysToAccrue = ChronoUnit.DAYS.between(accrualStartDate,
                                accrualDate);


                        // EOD accrual already successfully processed no need to run again...
                        if(accrualRecordModel != null && accrualDate.equals(accrualRecordModel.getAccrualDate())) {
                                eodStatus[0] = EODStatusEnum.Successful.name();
                                eodMessage.append(String.format(
                                        "\nEodActivitiesService | Skipping | Interest accrual for loan :%s already Successfully processed", loan.getLoanAccount()));


                                EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                        .loanAccountNumber(loan.getLoanAccount())
                                        .loanId(loan.getLoanId().toString())
                                        .build();
                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                eodLogDataDto.setLogMessage(String.format(
                                        "EodActivitiesService | Skipping |  Interest accrual for loan :%s already Successfully processed",
                                        loan.getLoanAccount()));
                                eodLogDataDto.setTotalSuccessful(1);
                                eodLogDataDto.setActivityStatus(eodStatus[0]);
                                eodLogDataDto.setLogMessage(eodMessage.toString());

                                return eodLogDataDto;

                        }

                        //Get all repayment schedules
                        List<LoanRepaymentScheduleModel> loanRepaymentSchedules = loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loan.getLoanId());

                        // check if loan is paid off
                        LoanRepaymentScheduleModel lastSchedule = loanRepaymentSchedules.get(loanRepaymentSchedules.size()-1);

                        Map<Long, LoanRepaymentScheduleModel> repaymentSchedulesForAccrual = new HashMap<>();

                        if (lastSchedule != null && lastSchedule.getPaymentStatus() == LoanRepaymentStatus.PAID) {

                                closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());

                                EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                        .loanAccountNumber(loan.getLoanAccount())
                                        .loanId(loan.getLoanId().toString())
                                        .repaymentScheduleId(lastSchedule.getId().toString())
                                        .build();
                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                eodLogDataDto.setLogMessage(String.format(
                                        "EodActivitiesService | Skipping |  Fully paid off schedule id:%s, Loan id %s",
                                        lastSchedule.getId(), loan.getLoanAccount()));
                                eodLogDataDto.setActivityStatus(eodStatus[0]);
                                eodLogDataDto.setTotalSuccessful(1);


                                log.info("EodActivitiesService | skipped : {} | Loan fully paid off",
                                        loan.getLoanId());

                        } else if (lastSchedule == null) {

                                EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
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

                                //Check for sole repayment schedules
                                LoanRepaymentScheduleModel soleRepaymentSchedule = loanRepaymentSchedules.stream()
                                        .filter(repaymentSchedule -> !LoanRepaymentStatus.PAID.equals(repaymentSchedule.getPaymentStatus()) &&
                                                accrualStartDate.isBefore(repaymentSchedule.getDueDate()) && accrualDate.isBefore(repaymentSchedule.getDueDate()))
                                        .findFirst().orElse(null);

                                if(soleRepaymentSchedule != null) {

                                        repaymentSchedulesForAccrual.put(daysToAccrue, soleRepaymentSchedule);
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


                        repaymentSchedulesForAccrual.entrySet().stream()
                                .forEach(repaymentScheduleForAccrual -> {
                                        EffectiveLoanDetailsDto effectiveLoanDetails = LoanRepaymentScheduleService
                                                .getEffectiveLoanDetails(loan, false);

                                        long daysToAccrueFor = repaymentScheduleForAccrual.getKey();

                                        dueRepayment[0] = repaymentScheduleForAccrual.getValue();

                                        switch (loan.getRepaymentFrequency()) {
                                                case DAILY:
                                                        accrueInterest[0] = effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal());
                                                        break;
                                                case WEEKLY:
                                                        accrueInterest[0] = (effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(
                                                                                CommonUtil.DAYS_IN_WEEK), CommonUtil.DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_EVEN)
                                                                .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                                        break;
                                                case MONTHLY:
                                                        accrueInterest[0] = (effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(
                                                                                CommonUtil.DAYS_IN_MONTH), CommonUtil.DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_EVEN)
                                                                .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                                        break;
                                                case QUARTERLY:
                                                        accrueInterest[0] = (effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(
                                                                                CommonUtil.MONTHS_IN_QUARTER), CommonUtil.DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_EVEN)
                                                                .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                                        break;

                                                case BI_ANNUALLY:
                                                        accrueInterest[0] = (effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(
                                                                                CommonUtil.MONTHS_IN_HALF_YEAR), CommonUtil.DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_EVEN)
                                                                .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                                        break;
                                                case ANNUALLY:
                                                        accrueInterest[0] = (effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf(
                                                                                CommonUtil.MONTHS_IN_YEAR), CommonUtil.DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_EVEN)
                                                                .multiply(BigDecimal.valueOf(daysToAccrueFor));

                                                        break;

                                                case CUSTOM:

                                                        accrueInterest[0] = (effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf((long) CommonUtil
                                                                                .convertCustomTenorToDays(
                                                                                        loan.getCustomTenorDuration())
                                                                                * loan.getCustomTenor()), CommonUtil.DECIMAL_RESOLUTION,
                                                                        RoundingMode.HALF_EVEN)
                                                                .multiply(BigDecimal.valueOf(daysToAccrueFor));
                                                        break;
                                        }


                                        if (accrueInterest[0].compareTo(BigDecimal.ZERO) == 0) {
                                                log.info("EodActivitiesService | Zero interest calculated for loan, skipping journal posting | Loan ID: {} | Interest [{}]",
                                                        loan.getLoanAccount(), accrueInterest[0]);

                                                eodStatus[0] = EODStatusEnum.Successful.name();
                                                eodMessage.append(String.format(
                                                        "EodActivitiesService | Skipping | Zero interest calculated for loan accrual, skipping journal posting on repayment schedule :%s on loan :%s",
                                                        dueRepayment[0].getId(), loan.getLoanAccount()));

                                        }

                                        BigDecimal interestAccruedToBePosted = accrueInterest[0];

                                        log.info("EodActivitiesService | calculated Interest accrued for loan | Loan ID: {} | Interest [{}] | Accrued [{}]",
                                                loan.getLoanId(), accrueInterest[0], interestAccruedToBePosted);


                                    try {
                                        accountingEntries[0] = postInterestAccural(loan, accessToken, interestAccruedToBePosted);
                                    } catch (Exception e) {
                                        throw new RuntimeException(e);
                                    }


                                    EODAccrualRecordModel eodAccuralRecord = new EODAccrualRecordModel();
                                        eodAccuralRecord.setLoanId(loan.getLoanId());
                                        eodAccuralRecord.setRepaymentScheduleId(dueRepayment[0].getId());
                                        eodAccuralRecord.setAccrualDate(LocalDate.now());
                                        eodAccuralRecord.setAmount(interestAccruedToBePosted);
                                        eodAccuralRecord.setStatus(EODStatusEnum.Successful);
                                        eodAccuralRecord.setDescription("Interest Accrual for loan ID [" + loan.getLoanId() + "]");
                                        eodAccrualRecordRepository.save(eodAccuralRecord);

                                        eodLogDataDto.setActivityStatus(eodStatus[0]);
                                        eodLogDataDto.setLogMessage(eodMessage.append(String.format("\nEodActivitiesService | accrual processed | interest %.2f, on due repayment :%s on loan :%s",
                                                interestAccruedToBePosted, dueRepayment[0].getId(), loan.getLoanAccount())).toString());
                                        eodLogDataDto.setTotalSuccessful(1);
                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .calculatedInterest(interestAccruedToBePosted)
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .amountToAccrue(accrueInterest[0])
                                                .interestAccrualLedgerCode(accountingEntries[0] != null
                                                        ? accountingEntries[0]
                                                        .getRight().stream()
                                                        .map(CreditEntries::getCreditAccountNumber)
                                                        .collect(Collectors
                                                                .joining(", "))
                                                        : "")
                                                .repaymentScheduleId(dueRepayment[0].getId().toString())
                                                .build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));


                                        loan.setLastEodDate(LocalDateTime.now());
                                        loanRepository.save(loan);

                                        dueRepayment[0].setInterestAccrued(accrueInterest[0]);
                                        loanRepaymentScheduleRepository.save(dueRepayment[0]);


                                });

                        } catch (Exception e) {
                                log.error("Error accruing loans", e);

                                log.error(
                                        "EodActivitiesService | Error processsing interest accrual for loan ID ["
                                                + loan.getLoanId() + "]",
                                        e);

                                EODAccrualRecordModel eodAccuralRecord = new EODAccrualRecordModel();
                                eodAccuralRecord.setLoanId(loan.getLoanId());
                                eodAccuralRecord.setRepaymentScheduleId(dueRepayment[0].getId());
                                eodAccuralRecord.setAccrualDate(LocalDate.now());
                                eodAccuralRecord.setAmount(accrueInterest[0]);
                                eodAccuralRecord.setStatus(EODStatusEnum.Failed);
                                eodAccuralRecord.setDescription(
                                        "Failed to accrue interest for loan ID [" + loan.getLoanId() + "]"
                                                + e.getMessage());

                                eodAccrualRecordRepository.save(eodAccuralRecord);

                                eodLogDataDto.setActivityStatus(EODStatusEnum.Failed.name());
                                eodLogDataDto.setLogMessage(eodMessage.append(String.format(
                                        "EodActivitiesService | accrual processing failed | interest %.2f, on due repayment :%s on loan :%s",
                                        accrueInterest[0], dueRepayment[0] != null ? dueRepayment[0].getId() : "", loan.getLoanId())).toString());
                                eodLogDataDto.setTotalFailed(1);

                                EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                        .calculatedInterest(accrueInterest[0])
                                        .loanAccountNumber(loan.getLoanAccount())
                                        .loanId(loan.getLoanId().toString())
                                        .amountToAccrue(accrueInterest[0])
                                        .interestAccrualLedgerCode(accountingEntries[0] != null
                                                ? accountingEntries[0]
                                                .getRight().stream()
                                                .map(CreditEntries::getCreditAccountNumber)
                                                .collect(Collectors
                                                        .joining(", "))
                                                : "")
                                        .reasonForFailure("Failed to accrue interest for loan ID [" + loan.getLoanId() + "]"
                                                + e.getMessage())
                                        .build();

                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                eodLogDataDto.setHasActivityRunEnded(executorIsLast);
                                eodLogDataDto.setTimeStamp(LocalDateTime.now());

                                loan.setLastEodDate(LocalDateTime.now());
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

        public void logEODActivity(EODLogDataDto eodLogDataDto) {

                try {
                        EODLogDto eodLogDto = new EODLogDto();

                        eodLogDataDto.setTimeStamp(LocalDateTime.now());

                        eodLogDto.setLogData(List.of(eodLogDataDto));

                        eodActivityLoggingClient.logEODActivity(eodLogDto);

                        log.info("logging EOC accural activity {}", eodLogDto.toString());

                } catch (Exception ex) {
                        log.info("Error logging EOC accural activity {}", ex.getMessage());
                }

        }

        private Pair<List<DebitEntries>, List<CreditEntries>> postInterestAccural(LoanModel loan, String accessToken,
                        BigDecimal interestAccrued) throws Exception {

                List<TransactionJournalDto.CreditEntries> creditEntries = new ArrayList<>();
                List<TransactionJournalDto.DebitEntries> debitEntries = new ArrayList<>();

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
                                                .debitNarration(String.format("Interest Accrual - Loan: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()))
                                                .debitAmount(interestAccrued)
                                                .build();

                                debitEntries.add(debitEntry);
                        } else {
                                CreditEntries creditEntry = CreditEntries.builder()
                                                .creditAccountNumber(ledger.getAccountNumber())
                                                .creditNarration(String.format("Interest Accrual - Loan: %s - Loan Ref: %s", loan.getProductName(), loan.getLoanAccount()))
                                                .creditAmount(interestAccrued)
                                                .build();

                                creditEntries.add(creditEntry);
                        }

                });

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

                return new ImmutablePair<>(debitEntries, creditEntries);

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

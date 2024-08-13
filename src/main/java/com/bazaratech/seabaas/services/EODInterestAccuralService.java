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
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.CreditEntries;
import com.bazaratech.seabaas.dto.request.CustomerJournalDto.DebitEntries;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.model.*;
import com.bazaratech.seabaas.repository.*;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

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
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.Constants.*;
import static com.bazaratech.seabaas.util.DateTimeUtil.getUTCDateTimeStamp;

@Service
public class EODInterestAccuralService {

        private static final Logger log = LoggerFactory.getLogger(EODInterestAccuralService.class);

        private final EODAccuralRecordRepository eodAccuralRecordRepository;
        private final LoanRepository loanRepository;
        private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
        private final AccuralRecordRepository accuralRecordRepository;
        private final RetrieveProductCreditFactoryDetails productDetails;
        private final ObjectMapper objectMapper;
        private JournalResponseStatus journalResponseStatus;
        private final LoanDisbursementService loanDisbursementService;
        private final AccountRetrieverClient accountRetrieverClient;
        private final AccountManagementClient accountManagementClient;
        private final EODActivityLoggingClient eodActivityLoggingClient;

        public EODInterestAccuralService(EODAccuralRecordRepository eodAccuralRecordRepository,
                        LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                        AccuralRecordRepository accuralRecordRepository,
                        RetrieveProductCreditFactoryDetails productDetails,
                        ObjectMapper objectMapper, LoanDisbursementService loanDisbursementService,
                        AccountRetrieverClient accountRetrieverClient,
                        AccountManagementClient accountManagementClient,
                        EODActivityLoggingClient eodActivityLoggingClient) {
                this.eodAccuralRecordRepository = eodAccuralRecordRepository;
                this.loanRepository = loanRepository;
                this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
                this.accuralRecordRepository = accuralRecordRepository;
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

                                        // check if loan is paid off
                                        LoanRepaymentScheduleModel lastSchedule = loanRepaymentScheduleRepository
                                                .findLastRepaymentSchedule(loan.getLoanId());

                                        if (lastSchedule != null && lastSchedule.getPaymentStatus() == LoanRepaymentStatus.PAID) {

                                                closePaidOffLoans(loan.getLoanId(), loan.getLoanAccount());

                                                EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                        .loanAccountNumber(loan.getLoanAccount())
                                                        .loanId(loan.getLoanId().toString())
                                                        .repaymentScheduleId(lastSchedule.getId().toString())
                                                        .build();
                                                eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));
                                                eodLogDataDto.setLogMessage(String.format(
                                                        "EodActivitiesService | Skipping | Loan fully paid off schedule id:%s, Loan id %s",
                                                        lastSchedule.getId(), loan.getLoanAccount()));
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
                                                        "EodActivitiesService | Unable to process interest accrual | No repayment schedule found Loan id %s",
                                                        loan.getLoanAccount()));
                                                eodLogDataDto.setTotalFailed(1);


                                                log.info("EodActivitiesService | failed : {} | Loan repayment schedule not found",
                                                        loan.getLoanAccount());
                                        } else{

                                                calculateInterestAccrued(loan, executorIsLast[0], eodLogDataDto, token);

                                        }



                                        eodLogDataDto.setHasActivityRunEnded(executorIsLast[0]);
                                        eodLogDataDto.setTimeStamp(LocalDateTime.now());
                                        logEODActivity(eodLogDataDto);

                                } catch (Exception e) {

                                        BeanUtils.copyProperties(eodLogDataDtoTemplate, eodLogDataDto);

                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .reasonForFailure(String.format("Error processing accrual for loan %s | %s", loan.getLoanId(),
                                                        CommonUtil.getStackTraceAsString(e, 4)))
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
                        log.error("Error executing EODInterestAccrualService | processInterestAccrualForDisbursedLoans |", ex.getMessage());
                }

        }

        public EODLogDataDto calculateInterestAccrued(LoanModel loan, Boolean executorIsLast, EODLogDataDto eodLogDataDto, String accessToken) {

                // calculate interest accured for the day
                log.info("EodActivitiesService | calculating Interest accured for loan | Loan ID: {}",
                                loan.getLoanId());
                List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                                .findByLoanIdOrderByDueDateAsc(loan.getLoanId());

                BigDecimal accrueInterest = BigDecimal.ZERO;
                BigDecimal currentInterestAccrued = BigDecimal.ZERO;
                Pair<List<DebitEntries>, List<CreditEntries>> accountingEntries = null;

                int j = 0;
                while (j < loanRepaymentSchedule.size()) {

                        LoanRepaymentScheduleModel duePayment = null;


                        try {

                                int i = j++; // increment j after assigning to i for use in the loop

                                currentInterestAccrued = loanRepaymentSchedule.get(i).getInterestAccrued() == null
                                                ? BigDecimal.ZERO
                                                : loanRepaymentSchedule.get(i).getInterestAccrued();

                                duePayment = loanRepaymentSchedule.get(i);

                                if (duePayment.getPaymentStatus() == LoanRepaymentStatus.PAID) {

                                        eodLogDataDto.setActivityStatus("Successful");
                                        eodLogDataDto.setLogMessage(String.format(
                                                        "EodActivitiesService | Skipping | Interest on due repayment %s on loan already paid %s",
                                                        duePayment.getId(), loan.getLoanAccount()));

                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .repaymentScheduleId(duePayment.getId().toString())
                                                .build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));


                                        eodLogDataDto.setTotalSuccessful(1);

                                        break;
                                }

                                // check if loan need interest accural
                                if (duePayment.getInterest() == null
                                                || duePayment.getInterest()
                                                                .compareTo(BigDecimal.ZERO) == 0.0) {

                                        eodLogDataDto.setActivityStatus("Successful");
                                        eodLogDataDto.setLogMessage(String.format(
                                                        "EodActivitiesService | Skipping | No interest on due repayment :%s on loan :%s",
                                                        duePayment.getId(), loan.getLoanAccount()));

                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .repaymentScheduleId(duePayment.getId().toString())
                                                .build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                        eodLogDataDto.setTotalSuccessful(1);
                                        break;
                                }


                                //TODO: Seek clarification on why we are skipping this....
                                // check if interest has been fully accrued for the schedule except the last
                                if ((currentInterestAccrued.compareTo(duePayment
                                                                        //TODO: Also need to understand this final condition
                                                .getInterest()) >= 0) && ((i + 1) != loanRepaymentSchedule.size())) {
                                        //I don't think this condition is completely impossible

                                        eodLogDataDto.setActivityStatus("Successful");
                                        eodLogDataDto.setLogMessage(String.format(
                                                        "EodActivitiesService | Skipping | Incomplete interest accrued on due repayment :%s on loan :%s",
                                                        duePayment.getId(), loan.getLoanAccount()));

                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .repaymentScheduleId(duePayment.getId().toString())
                                                .build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                        eodLogDataDto.setTotalFailed(1);
                                        break;
                                }

                                EffectiveLoanDetailsDto effectiveLoanDetails = LoanRepaymentScheduleService
                                                .getEffectiveLoanDetails(loan, false);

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
                                                accrueInterest = effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal());
                                                break;
                                        case WEEKLY:
                                                if (isPastDue) {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.DAYS_IN_WEEK), 6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(daysToDueDate
                                                                                        + CommonUtil.DAYS_IN_WEEK));
                                                } else {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.DAYS_IN_WEEK), 6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(Math.abs(
                                                                                        daysToDueDate - CommonUtil.DAYS_IN_WEEK)));
                                                }
                                                break;
                                        case MONTHLY:
                                                if (isPastDue) {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.DAYS_IN_MONTH), 6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(daysToDueDate
                                                                                        + CommonUtil.DAYS_IN_MONTH));
                                                } else {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.DAYS_IN_MONTH), 6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(Math.abs(
                                                                                        daysToDueDate - CommonUtil.DAYS_IN_MONTH)));
                                                }
                                                break;
                                        case QUARTERLY:
                                                if (isPastDue) {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.MONTHS_IN_QUARTER),
                                                                                        6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(daysToDueDate
                                                                                        + CommonUtil.MONTHS_IN_QUARTER));
                                                } else {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.MONTHS_IN_QUARTER),
                                                                                        6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(
                                                                                        BigDecimal.valueOf(Math.abs(
                                                                                                        daysToDueDate - CommonUtil.MONTHS_IN_QUARTER)));
                                                }
                                                break;

                                        case BI_ANNUALLY:
                                                if (isPastDue) {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.MONTHS_IN_HALF_YEAR),
                                                                                        6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(daysToDueDate
                                                                                        + CommonUtil.MONTHS_IN_HALF_YEAR));
                                                } else {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.MONTHS_IN_HALF_YEAR),
                                                                                        6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal
                                                                                        .valueOf(Math.abs(daysToDueDate
                                                                                                        - CommonUtil.MONTHS_IN_HALF_YEAR)));
                                                }
                                                break;
                                        case ANNUALLY:
                                                if (isPastDue) {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.MONTHS_IN_YEAR), 6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(daysToDueDate
                                                                                        + CommonUtil.MONTHS_IN_YEAR));
                                                } else {
                                                        accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                        .multiply(loan.getPrincipal()))
                                                                        .divide(BigDecimal.valueOf(
                                                                                        CommonUtil.MONTHS_IN_YEAR), 6,
                                                                                        RoundingMode.HALF_EVEN)
                                                                        .multiply(BigDecimal.valueOf(Math.abs(
                                                                                        daysToDueDate - CommonUtil.MONTHS_IN_YEAR)));
                                                }
                                                break;

                                        case CUSTOM:

                                                accrueInterest = (effectiveLoanDetails.getPeriodRate()
                                                                .multiply(loan.getPrincipal()))
                                                                .divide(BigDecimal.valueOf((long) CommonUtil
                                                                                .convertCustomTenorToDays(
                                                                                        loan.getCustomTenorDuration())
                                                                                * loan.getCustomTenor()), 6,
                                                                                RoundingMode.HALF_EVEN)
                                                                .multiply(BigDecimal.valueOf(daysToDueDate));

                                }


                                if (accrueInterest.compareTo(BigDecimal.ZERO) == 0) {
                                        log.info(
                                                        "EodActivitiesService | Zero interested calculated for loan, journal skipping | Loan ID: {} | Interest [{}]",
                                                        loan.getLoanAccount(), accrueInterest);

                                        eodLogDataDto.setActivityStatus("Successful");
                                        eodLogDataDto.setLogMessage(String.format(
                                                "EodActivitiesService | Skipping | Zero interest on due repayment :%s on loan :%s",
                                                duePayment.getId(), loan.getLoanAccount()));
                                        eodLogDataDto.setTotalSuccessful(1);

                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .repaymentScheduleId(duePayment.getId().toString())
                                                .build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));

                                        break;
                                }

                                BigDecimal interestAccruedToBePosted = accrueInterest.subtract(currentInterestAccrued);

                                log.info(
                                                "EodActivitiesService | calculated Interest accured for loan | Loan ID: {} | Interest [{}] | Accrued [{}]",
                                                loan.getLoanId(), accrueInterest, interestAccruedToBePosted);

                                
                                        accountingEntries = postInterestAccural(loan, accessToken,
                                                        interestAccruedToBePosted);

                                        AccuralRecordModel accuralRecord = new AccuralRecordModel();
                                        accuralRecord.setLoanId(loan.getLoanId());
                                        accuralRecord.setAmount(interestAccruedToBePosted);
                                        accuralRecord.setAccuralDate(LocalDateTime.now());
                                        accuralRecord.setType("INTEREST ACCRUAL");
                                        accuralRecord.setDescription(
                                                        "Interest Accrual for loan ID [" + loan.getLoanId() + "]");

                                        accuralRecordRepository.save(accuralRecord);

                                        EODAccuralRecordModel eodAccuralRecord = new EODAccuralRecordModel();
                                        eodAccuralRecord.setLoanId(loan.getLoanId());
                                        eodAccuralRecord.setRepaymentScheduleId(loanRepaymentSchedule.get(i).getId());
                                        eodAccuralRecord.setAccuralDate(LocalDateTime.now());
                                        eodAccuralRecord.setAmount(interestAccruedToBePosted);
                                        eodAccuralRecord.setStatus("SUCCESS");
                                        eodAccuralRecord.setDescription(
                                                        "Interest Accrual for loan ID [" + loan.getLoanId() + "]");
                                        eodAccuralRecordRepository.save(eodAccuralRecord);

                                        eodLogDataDto.setActivityStatus("Successful");
                                        eodLogDataDto.setLogMessage(String.format(
                                                        "EodActivitiesService | accrual processed | interest %.2f, on due repayment :%s on loan :%s",
                                                        interestAccruedToBePosted, duePayment.getId(), loan.getLoanAccount()));
                                        eodLogDataDto.setTotalSuccessful(1);
                                        EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                        .calculatedInterest(interestAccruedToBePosted)
                                                        .loanAccountNumber(loan.getLoanAccount())
                                                        .loanId(loan.getLoanId().toString())
                                                        .amountToAccrue(accrueInterest)
                                                        .interestAccrualLedgerCode(accountingEntries != null
                                                                        ? accountingEntries
                                                                                        .getRight().stream()
                                                                                        .map(CreditEntries::getCreditAccountNumber)
                                                                                        .collect(Collectors
                                                                                                        .joining(", "))
                                                                        : "")
                                                        .repaymentScheduleId(duePayment.getId().toString())
                                                        .build();
                                        eodLogDataDto.setLogObjects(List.of(eodLogObjectDto));




                                        loan.setLastEodDate(LocalDateTime.now());
                                        loanRepository.save(loan);

                                        loanRepaymentSchedule.get(i).setInterestAccrued(accrueInterest);
                                        loanRepaymentScheduleRepository.save(loanRepaymentSchedule.get(i));

                                        //return eodLogDataDto;
                     

                        } catch (Exception e) {
                                log.error("Error accruing loans", e);

                                log.error(
                                                "EodActivitiesService | Error processsing interest accrual for loan ID ["
                                                                + loan.getLoanId() + "]",
                                                e);

                                EODAccuralRecordModel eodAccuralRecord = new EODAccuralRecordModel();
                                eodAccuralRecord.setLoanId(loan.getLoanId());
                                eodAccuralRecord.setRepaymentScheduleId(loanRepaymentSchedule.get(j).getId());
                                eodAccuralRecord.setAccuralDate(LocalDateTime.now());
                                eodAccuralRecord.setAmount(accrueInterest.subtract(currentInterestAccrued));
                                eodAccuralRecord.setStatus("FAILED");
                                eodAccuralRecord.setDescription(
                                                "Failed to accrue interest for loan ID [" + loan.getLoanId() + "]"
                                                                + e.getMessage());

                                eodAccuralRecordRepository.save(eodAccuralRecord);

                                eodLogDataDto.setActivityStatus("Failed");
                                eodLogDataDto.setLogMessage(String.format(
                                        "EodActivitiesService | accrual processing failed | interest %.2f, on due repayment :%s on loan :%s",
                                        accrueInterest.subtract(currentInterestAccrued), duePayment != null ? duePayment.getId() : "", loan.getLoanId()));
                                eodLogDataDto.setTotalFailed(1);

                                EODAccuralLogObjectDto eodLogObjectDto = EODAccuralLogObjectDto.builder()
                                                .calculatedInterest(accrueInterest.subtract(currentInterestAccrued))
                                                .loanAccountNumber(loan.getLoanAccount())
                                                .loanId(loan.getLoanId().toString())
                                                .amountToAccrue(accrueInterest)
                                                .interestAccrualLedgerCode(accountingEntries != null
                                                                ? accountingEntries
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

                                return eodLogDataDto;

                        }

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

        public List<EODAccuralRecordModel> getRecords() {
                return eodAccuralRecordRepository.findAll();
        }

}

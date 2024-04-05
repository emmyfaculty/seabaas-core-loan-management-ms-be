package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.EODRecordRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class EODService {
    private final LoanRepository loanRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private EODRecordRepository eodRecordRepository;
    private LoanDisbursementService loanDisbursementService;

    public EODService(LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository,
                      EODRecordRepository eodRecordRepository, LoanDisbursementService loanDisbursementService) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodRecordRepository = eodRecordRepository;
        this.loanDisbursementService = loanDisbursementService;
    }


    @Async
    @Scheduled(cron = "${job.schedules.loan-disbursement-cron}") // run midnight every day
    public void runEODService() {

        log.info("EodActivitiesService | STARTED");

        // get all loan scheduled that is not due and check if it should be due.
        loanRepaymentScheduleRepository.findAllByPaymentStatusAndDueDateBefore(LoanRepaymentStatus.NOT_DUE, LocalDateTime.now()).forEach(schedule -> {
            // update schedule to due

            if (schedule.getGracePeriod() != null && schedule.getGracePeriod().isAfter(LocalDateTime.now())) {
                schedule.setPaymentStatus(LoanRepaymentStatus.LATE);
            } else {
                schedule.setPaymentStatus(LoanRepaymentStatus.DUE);
            }
            loanRepaymentScheduleRepository.save(schedule);
        });

        log.info("EodActivitiesService | LOAN DISBURSEMENT");
        loanRepository.findAllByStatusAndDisburseMethod(LoanStatus.APPROVED, DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)
                .stream().filter(loan -> loan.getDisburseDate().compareTo(Timestamp.valueOf(LocalDateTime.now())) <= 0).forEach(loan -> {
                    log.info("Processing Loan disbursement for Loan ID [" + loan.getLoanId() + "]");
                    loanDisbursementService.disburseLoanToCustomer(loan, "");
                });


        // get all loans that are disbursed
        /* loanRepository.findAllByStatus(LoanStatus.DISBURSED).forEach(loan -> {

            // ensure EOD hasn't run for current loan
            Optional<EODRecordModel> eodRecordOptional = eodRecordRepository.findByLoanIdAndRunDate(loan.getLoanId(), LocalDateTime.now().toLocalDate());
            if (eodRecordOptional.isPresent()) {
                log.info("EodActivitiesService | skipped : {} | EOD already run for today", loan.getLoanId());
                return;
            }


            // process repayment


            // process interest accrual
            if (loan.getInterestAccrualOption() != InterestAccrualOptionEnum.ON_REQUEST_APPROVAL){
                calculateInterestAccured(loan);

            }

            // process penalties

            List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
            loanRepaymentSchedule.forEach(schedule -> {
                // process penalties
                // process repayment interest
                // process repayment principal
            });

            EODRecordModel eodRecord = new EODRecordModel();
            eodRecord.setLoanId (loan.getLoanId()); 
            eodRecord.setRunDate(LocalDateTime.now().toLocalDate());
            eodRecord.setCreatedAt(LocalDateTime.now());
            eodRecord.setApprovedBy("SYSTEM");
            eodRecord.setApprovedById(null);

            eodRecordRepository.save(eodRecord); 
        }); */


    }

    public void calculateInterestAccured(LoanModel loan) {
        // calculate interest accured for the day
        EffectiveLoanDetailsDto effiectiveRates = LoanRepaymentScheduleService.getEffectiveLoanDetails(loan);

        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
        loanRepaymentSchedule.forEach(schedule -> {
            Double interestAccrued = schedule.getInterestAccrued();
            // calculate interest accrued for the day
            if (schedule.getPaymentStatus() == LoanRepaymentStatus.PAID) {
                return;
            } else {
                if (interestAccrued.equals(schedule.getInterest())) {
                    return;
                } else {
                    schedule.setInterestAccrued(interestAccrued + (effiectiveRates.getRate() * schedule.getPrincipal()));
                    loanRepaymentScheduleRepository.save(schedule);
                }
            }
        });

    }

}

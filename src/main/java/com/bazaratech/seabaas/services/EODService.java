package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.repository.EODRecordRepository;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.sql.Timestamp;
import java.time.LocalDateTime;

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

        loanRepository.findAllByStatus(LoanStatus.APPROVED)
                        .stream().filter(loan ->
                        loan.getDisburseDate().compareTo(Timestamp.valueOf(LocalDateTime.now())) <= 0).forEach(loan -> {
                            try {
                                log.info("Processing Loan disbursement for Loan ID [" + loan.getLoanId()+"]");
                                loanDisbursementService.disburseLoanToCustomer(loan, "");
                            } catch (JsonProcessingException ex) {
                                log.error("JSON processing exception occurred while converting journal request and response object to json objects: " + ex.getMessage());
                            }
                });
        
        /* loanRepository.findAllByStatus(LoanStatus.DISBURSED).forEach(loan -> {

            // ensure EOD hasn't run for current loan
            Optional<EODRecordModel> eodRecordOptional = eodRecordRepository.findByLoanIdAndRunDate(loan.getLoanId(), LocalDateTime.now().toLocalDate());
            if (eodRecordOptional.isPresent()) {
                log.info("EodActivitiesService | skipped : {} | EOD already run for today", loan.getLoanId());
                return;
            }

            // calculate interest accured for the day 
            EffectiveLoanDetailsDto effiectiveRates = LoanRepaymentScheduleService.getEffectiveLoanDetails(loan);

            // calculate penalty accured for the day 

            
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
        });
         */
    }

}

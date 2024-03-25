package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.model.EODRecordModel;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class EODService {
    private final LoanRepository loanRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private EODRecordRepository eodRecordRepository;

    public EODService(LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, EODRecordRepository eodRecordRepository) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.eodRecordRepository = eodRecordRepository;
    }


    @Async
    //@Scheduled(cron = "0 0 0 * * *") // run midnight every day
    public void runEODService() {

        log.info("EodActivitiesService | STARTED");
        
        loanRepository.findAllByStatus(LoanStatus.DISBURSED).forEach(loan -> {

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


    }

}

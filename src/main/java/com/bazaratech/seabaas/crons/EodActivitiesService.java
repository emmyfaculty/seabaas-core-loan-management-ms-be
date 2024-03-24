package com.bazaratech.seabaas.crons;

import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EodActivitiesService {
    private final LoanRepository loanRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;

    public EodActivitiesService(LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
    }


    @Async
    @Scheduled(cron = "0 0 0 * * *") // run midnight every day
    public void runEODService() {
        
        loanRepository.findAllWhereLoanStatusIsDisbursed().forEach(loan -> {
            List<LoanModel> loanRepaymentSchedule = loanRepaymentScheduleRepository.findAllByLoanId(loan.getId());
            loanRepaymentSchedule.forEach(schedule -> {
                // process penalties
                // process repayment interest
                // process repayment principal
            });
        });

        log.info("EodActivitiesService | penaltiesAccrualProcessor | STARTED");
    }

    // @Async
    // @Scheduled(cron = "0 0 0 * * *") // run midnight every day
    // public void penaltiesAccrualProcessor() {
    //     log.info("EodActivitiesService | penaltiesAccrualProcessor | STARTED");
    // }

    // @Async
    // @Scheduled(cron = "0 0 0 * * *") // run midnight every day
    // public void repaymentInterestAccrualProcessor() {
    //     log.info("EodActivitiesService | repaymentInterestAccrualProcessor | STARTED");
    // }

    // @Async
    // @Scheduled(cron = "0 0 0 * * *") // run midnight every day
    // public void repaymentPrincipalAccrualProcessor() {
    //     log.info("EodActivitiesService | repaymentPrincipalAccrualProcessor | STARTED");
    // }
}

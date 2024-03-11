package com.bazaratech.seabaas.crons;

import com.bazaratech.seabaas.model.LoanModel;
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

    public EodActivitiesService(LoanRepository loanRepository) {
        this.loanRepository = loanRepository;
    }
    @Async
    @Scheduled(cron = "5 * * * * *") // run midnight every day
    public void interestAccrualProcessor() {
        log.info("EodActivitiesService | penaltiesAccrualProcessor | STARTED");
        List<LoanModel> loans = loanRepository.findAll();

        for (LoanModel loan : loans) {
            // Your interest calculation logic here
            double interestAccrued = Double.parseDouble(String.valueOf(loan.getPrincipal())) * Double.valueOf(loan.getInterestRate()) / 100;

            log.info("dailyInterestAccrual | interestAccrued: {}", interestAccrued);
            //loan.setBalance(loan.getBalance() + interestAccrued);

            // Update the loan in the database
            //loanRepository.save(loan);
        }
    }
    @Async
    @Scheduled(cron = "5 * * * * *") // run midnight every day
    public void penaltiesAccrualProcessor() {
        log.info("EodActivitiesService | penaltiesAccrualProcessor | STARTED");
    }
    @Async
    @Scheduled(cron = "5 * * * * *") // run midnight every day
    public void repaymentInterestAccrualProcessor() {
        log.info("EodActivitiesService | repaymentInterestAccrualProcessor | STARTED");
    }
    @Async
    @Scheduled(cron = "5 * * * * *") // run midnight every day
    public void repaymentPrincipalAccrualProcessor() {
        log.info("EodActivitiesService | repaymentPrincipalAccrualProcessor | STARTED");
    }
}

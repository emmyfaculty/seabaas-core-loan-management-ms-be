package com.bazaratech.seabaas.processors;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.Configurations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

public class LoanDisbursementProducerService extends Thread{

    private final Configurations configurations;

    private final Logger log = LoggerFactory.getLogger(this.getClass());

    private final LoanRepository loanRepository;
    LinkedBlockingQueue<LoanModel> disbursementQ;

    public LoanDisbursementProducerService(Configurations configurations, LinkedBlockingQueue<LoanModel> disbursementQ, LoanRepository loanRepository) {
        this.configurations = configurations;
        this.loanRepository = loanRepository;
        this.disbursementQ = disbursementQ;
    }

    @Override
    public void run() {
        log.info("LoanDisbursementProducerService | Retrieving records");
        while(true) {
            //fetch records for processing
            //retrievePendingRecords(disbursementQ);
        }
    }

    private void retrievePendingRecords(LinkedBlockingQueue<LoanModel> disbursementQ) {
        long nextRetryTime = System.currentTimeMillis();
        List<LoanModel> transactions = loanRepository.findTop1000ByDisbursedAndPickedAndRetryCountLessThanEqualAndNextRetryTimeLessThanEqualAndIsLoanRequestAndApplicationStage(configurations.getDisbursedStatus(), configurations.getPickedStatus(), configurations.retryCount,nextRetryTime, true, LoanActivityState.APPROVED);
        if (!transactions.isEmpty()) {
            transactions.forEach(loanRecord -> {
                try {
                    disbursementQ.put(loanRecord);
                    log.info("LoanDisbursementProducerService | retrievePendingRecords | Picked for processing | Record: {}", loanRecord);
                    // update entry to picked
                    loanRecord.setPicked("Y");
                    loanRecord.setPickedDateTime(getCurrentTimestamp().toString());
                } catch (InterruptedException e) {
                    loanRecord.setDisbursed(configurations.getDisbursedStatus());
                    loanRecord.setPicked(configurations.getPickedStatus());
                    loanRecord.setRetryCount(loanRecord.getRetryCount() + 1);
                    loanRecord.setNextRetryTime(System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(configurations.retryDurationInMinutes));
                    log.error("LoanDisbursementProducerService | retrievePendingRecords | exception: ", e);
                }
                loanRepository.save(loanRecord);
            });
        }
        try {
            Thread.sleep(configurations.consumerDelay);
        } catch (InterruptedException ex) {
            log.error("LoanDisbursementProducerService | retrievePendingRecords | sleep had an error:");
        }
    }

}

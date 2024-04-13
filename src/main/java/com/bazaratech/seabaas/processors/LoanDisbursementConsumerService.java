package com.bazaratech.seabaas.processors;

import com.bazaratech.seabaas.model.LoanModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.LinkedBlockingQueue;

public class LoanDisbursementConsumerService implements Runnable {

    private final Logger log = LoggerFactory.getLogger(this.getClass());

    private final LinkedBlockingQueue<LoanModel> postingQ;

    public LoanDisbursementConsumerService(LinkedBlockingQueue<LoanModel> postingQ) {
        this.postingQ = postingQ;
    }

    @Override
    public void run() {
        try {
            while (true) {
                processRequest(postingQ.take());
            }
        } catch (Exception e) {
            log.error("LoanDisbursementConsumerService | Exception:{} ", e.getLocalizedMessage());
        }
    }
    //process request
    private void processRequest(LoanModel transactions) {
        log.info("LoanDisbursementConsumerService | processRequest | Record: {}", transactions);
        //Add logic for disbursement here
        //loanDisbursementService.disburseLoanToCustomer(transactions, "AccessToke");

    }
}

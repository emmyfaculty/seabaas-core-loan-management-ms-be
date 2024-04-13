package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.processors.LoanDisbursementConsumerService;
import com.bazaratech.seabaas.processors.LoanDisbursementProducerService;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.Configurations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;

@Service
public class LoanManagementProcessor {
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    @Value("${proc.threads}")
    private int threads;

    @Value("${proc.queue-size}")
    private int qSize;

    @Value("${proc.threading-enabled}")
    private String threadingEnabled;


    private final LoanRepository loanRepository;
    private final Configurations configurations;

    public LoanManagementProcessor(LoanRepository loanRepository, Configurations configurations) {
        this.loanRepository = loanRepository;
        this.configurations = configurations;
    }

    // Initialize defaults to prevent null pointer on some JVMs
    LinkedBlockingQueue<LoanModel> disbursementQ = new LinkedBlockingQueue<>(10);
    ExecutorService disbursementExecutor = Executors.newFixedThreadPool(5);
    LoanDisbursementConsumerService disbursementService = new LoanDisbursementConsumerService(new LinkedBlockingQueue<>(10));

    @EventListener(ApplicationReadyEvent.class)
    public void initializeArtifacts() {
        log.info("------------------- Running Loan Management Microservice initialization -------------------");
        log.info("***************************** SEABAAS LOAN MANAGEMENT MICROSERVICE STARTED *****************************");

        // Initialize executors and queues
        log.info("Initializing DisbursementService Logging Queue to size: " + qSize);
        disbursementQ = new LinkedBlockingQueue<>(qSize);
        log.info("Threading enabled: " + threadingEnabled);

        log.info("Initializing DisbursementService Executor to a thread-pool of: " + threads);
        disbursementExecutor = Executors.newFixedThreadPool(threads);

        //re-enqueue unprocessed TXNS
        log.info("Re-enqueuing un-disbursed Loan Transactions");
        loanRepository.requeueUndisbursedLoans(configurations.getPickedStatus(), configurations.getDisbursedStatus());
        log.info("Un-disbursed Loan Transactions Queued");
        //initialize processing threads
        if (threadingEnabled.equalsIgnoreCase("YES")) {
            log.info("Initializing thread pools...");
            disbursementService = new LoanDisbursementConsumerService(disbursementQ);
            // Start Thread pools
            for (int i = 0; i < threads; i++) {
                disbursementExecutor.execute(disbursementService);
            }
        } else {
            disbursementExecutor.execute(disbursementService);
        }
        LoanDisbursementProducerService transactionsRetriever = new LoanDisbursementProducerService(configurations, disbursementQ, loanRepository);
        transactionsRetriever.start();
    }

}

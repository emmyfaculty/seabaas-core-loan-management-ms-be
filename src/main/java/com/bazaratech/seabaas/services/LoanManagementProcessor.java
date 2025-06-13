package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.util.LoggerUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Service
public class LoanManagementProcessor {
    private final Logger log = LoggerFactory.getLogger(this.getClass());
//    @Autowired
//    private LoggerUtil log;

    public LoanManagementProcessor() {
    }

    @EventListener(ApplicationReadyEvent.class)
    public void initializeArtifacts() {
        log.info("------------------- Running Loan Management Microservice initialization -------------------");
        log.info("***************************** SEABAAS LOAN MANAGEMENT MICROSERVICE STARTED *****************************");

    }

}

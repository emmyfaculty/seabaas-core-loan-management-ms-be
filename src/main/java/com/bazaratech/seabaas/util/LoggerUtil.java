package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.elasticsearch.LogEntry;
import com.bazaratech.seabaas.services.ElasticSearchTransporter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Service;
import org.slf4j.helpers.MessageFormatter;
import java.text.MessageFormat;

@EnableAsync
@Service
public class LoggerUtil {
    private final ElasticSearchTransporter elasticSearchTransporter;
    private final String LOAN_LOGGER = "LOAN_LOGGER";
    private final Logger consoleLogger = LoggerFactory.getLogger(LoggerUtil.class);

    public LoggerUtil(ElasticSearchTransporter elasticSearchTransporter) {
        this.elasticSearchTransporter = elasticSearchTransporter;
    }

    @Async
    public void log(String level, String message, String logger, Object... params) {

        logToConsole(level, message, params);
        String formattedMessage = MessageFormatter.arrayFormat(message, params).getMessage();
        LogEntry logEntry = new LogEntry(level, formattedMessage, logger);
        elasticSearchTransporter.sendLog(logEntry);
    }

    public void info(String message, Object... params) {
        log("INFO", message, LOAN_LOGGER, params);
    }

    public void error(String message, Object... params) {
        log("ERROR", message, LOAN_LOGGER, params);
    }

    public void debug(String message, Object... params) {
        log("DEBUG", message, LOAN_LOGGER, params);
    }

    public void warn(String message, Object... params) {
        log("WARN", message, LOAN_LOGGER, params);
    }

    private void logToConsole(String level, String message, Object... params){
        switch(level.toUpperCase()){
            case "INFO" -> consoleLogger.info(message, params);
            case "ERROR" -> consoleLogger.error(message, params);
            case "DEBUG" -> consoleLogger.debug(message, params);
            case "WARN" -> consoleLogger.warn(message, params);
            default -> consoleLogger.trace(message, params);


        }

    }
}

package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.elasticsearch.LogEntry;
import com.bazaratech.seabaas.services.ElasticSearchTransporter;
import io.netty.util.internal.logging.MessageFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Service;

import java.text.MessageFormat;

@EnableAsync
@Service
public class LoggerUtil {
    private final ElasticSearchTransporter elasticSearchTransporter;
    private final String LOAN_LOGGER = "LOAN_LOGGER";
    private static final Logger logger = LoggerFactory.getLogger(LoggerUtil.class);

    public LoggerUtil(ElasticSearchTransporter elasticSearchTransporter) {
        this.elasticSearchTransporter = elasticSearchTransporter;
    }

    @Async
    public void log(String level, String message, String logger, Object... params) {
        if (params != null && params.length > 0) {
            message = MessageFormat.format(message, params);
        }
        LogEntry logEntry = new LogEntry(level, message, logger);
        elasticSearchTransporter.sendLog(logEntry);
    }

    public void info(String message) {
        log("INFO", message, LOAN_LOGGER);
    }

    public void info(String message, String logger) {
        log("INFO", message, logger);
    }

    public void info(String message, String logger, Object... params) {
        log("INFO", message, logger, params);
    }

    public void error(String message) {
        log("ERROR", message, LOAN_LOGGER);
    }

    public void error(String message, String logger) {
        log("ERROR", message, logger);
    }

    public void error(String message, String logger, Object... params) {
        log("ERROR", message, logger, params);
    }

    public void debug(String message) {
        log("DEBUG", message, LOAN_LOGGER);
    }

    public void debug(String message, String logger) {
        log("DEBUG", message, logger);
    }

    public void debug(String message, String logger, Object... params) {
        log("DEBUG", message, logger, params);
    }

    public void warn(String message) {
        log("WARN", message, LOAN_LOGGER);
    }

    public void warn(String message, String logger) {
        log("WARN", message, logger);
    }

    public void warn(String message, String logger, Object... params) {
        log("WARN", message, logger, params);
    }
}

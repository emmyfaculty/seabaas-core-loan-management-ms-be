package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.elasticsearch.LogEntry;
import com.bazaratech.seabaas.services.ElasticSearchTransporter;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Service;

import java.text.MessageFormat;

@EnableAsync
@Service
public class LoggerUtil {
    private final ElasticSearchTransporter elasticSearchTransporter;
    private final String LOAN_LOGGER = "LOAN_LOGGER";

    public LoggerUtil(ElasticSearchTransporter elasticSearchTransporter) {
        this.elasticSearchTransporter = elasticSearchTransporter;
    }

    @Async
    public void log(String level, String message, String logger, Object... params) {
        if (params != null && params.length > 0) {
            message = formatMessage(message, params);
        }
        LogEntry logEntry = new LogEntry(level, message, logger);
        elasticSearchTransporter.sendLog(logEntry);
    }

//    private String formatMessageWithPlaceholders(String message, Object... params) {
//        StringBuilder formattedMessage = new StringBuilder();
//        int paramIndex = 0;
//        for (int i = 0; i < message.length(); i++) {
//            char c = message.charAt(i);
//            if (c == '{' && i + 1 < message.length() && message.charAt(i + 1) == '}' && paramIndex < params.length) {
//                formattedMessage.append(params[paramIndex++]);
//                i++;
//            } else {
//                formattedMessage.append(c);
//            }
//        }
//        return formattedMessage.toString();
//    }

    private String formatMessage(String message, Object... params) {
        if (message == null || params == null || params.length == 0) {
            return message; // Return the original message if no placeholders or parameters
        }

        StringBuilder result = new StringBuilder();
        int paramIndex = 0;
        int i = 0;

        while (i < message.length()) {
            char currentChar = message.charAt(i);

            // Check for '{}' placeholder
            if (currentChar == '{' && i + 1 < message.length() && message.charAt(i + 1) == '}') {
                if (paramIndex < params.length) {
                    // Append the corresponding parameter or "null" if parameter is null
                    result.append(params[paramIndex] != null ? params[paramIndex].toString() : "null");
                    paramIndex++;
                } else {
                    // No matching parameter; retain "{}"
                    result.append("{}");
                }
                i += 2; // Skip the '{}'
            } else {
                // Append regular characters
                result.append(currentChar);
                i++;
            }
        }

        return result.toString();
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

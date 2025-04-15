package com.bazaratech.seabaas.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class JournalStatusCheckDto {
    private JournalStatusValue value;
    private String requestId;
    private String errorMessage;
    private Map<String, String> errors;
    private boolean hasError;
    private String responseCode;
    private String responseDescription;
    private String requestTime;
    private String responseTime;
    private double activityTime;
    private boolean isSuccess;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JournalStatusValue {
        private String transactionId;
        private String requestId;
    }
}

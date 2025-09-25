package co.peerless.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TransactionResponseDto {
    private Value value;
    private Object errors;
    private boolean hasError;
    private boolean isSuccess;
    private String requestId;
    private String requestTime;
    private double activityTime;
    private String errorMessage;
    private String responseCode;
    private String responseTime;
    private String responseDescription;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Value {
        private String requestId;
        private String transactionId;
    }
}

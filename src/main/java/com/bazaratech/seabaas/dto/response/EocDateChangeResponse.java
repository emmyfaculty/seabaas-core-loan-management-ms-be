package com.bazaratech.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Data
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class EocDateChangeResponse {

    private int totalCount;
    private int totalFailed;
    private int totalSuccessful;
    private int totalProcessing;
    private BigDecimal totalBalance;

    private Value value;

    private String requestId;
    private String errorMessage;
    private String message;

    private boolean hasError;
    private String responseCode;
    private String responseDescription;

    private String requestTime;
    private String responseTime;

    private String activityTime;
    private boolean isSuccess;

    private Integer pageNumber;
    private int pageSize;
    private int totalPages;

    private boolean hasPreviousPage;
    private boolean hasNextPage;

    @Data
    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Value {
        private String nextBusinessDay;
        private String date;
    }
}
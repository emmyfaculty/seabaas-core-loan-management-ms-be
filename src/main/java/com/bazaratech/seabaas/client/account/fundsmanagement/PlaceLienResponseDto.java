package com.bazaratech.seabaas.client.account.fundsmanagement;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class PlaceLienResponseDto {

    @JsonProperty("value")
    private ValueDTO value;

    @JsonProperty("errorMessage")
    private String errorMessage;

    @JsonProperty("hasError")
    private boolean hasError;

    @JsonProperty("message")
    private String message;

    @JsonProperty("requestTime")
    private LocalDateTime requestTime;

    @JsonProperty("responseTime")
    private LocalDateTime responseTime;

    @JsonProperty("isSuccess")
    private boolean isSuccess;


    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ValueDTO {

        @JsonProperty("activeLienRequestId")
        private UUID activeLienRequestId;

        @JsonProperty("accountNo")
        private String accountNo;

        @JsonProperty("branchCode")
        private String branchCode;

        @JsonProperty("endDate")
        private LocalDateTime endDate;

        @JsonProperty("lienAmount")
        private double lienAmount;

        @JsonProperty("batchId")
        private String batchId;
    }
}

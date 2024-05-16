package com.bazaratech.seabaas.client.account.opening;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountOpeningResponseDto {
    @JsonProperty("requestId")
    private String requestId;

    @JsonProperty("errorMessage")
    private String errorMessage;

    @JsonProperty("hasError")
    private boolean hasError;

    @JsonProperty("responseCode")
    private String responseCode;

    @JsonProperty("responseDescription")
    private String responseDescription;

    @JsonProperty("requestTime")
    private String requestTime;

    @JsonProperty("responseTime")
    private String responseTime;

    @JsonProperty("isSuccess")
    private boolean isSuccess;

}

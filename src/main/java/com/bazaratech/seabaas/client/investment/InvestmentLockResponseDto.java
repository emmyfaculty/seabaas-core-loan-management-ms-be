package com.bazaratech.seabaas.client.investment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvestmentLockResponseDto {
    @JsonProperty("succeeded")
    private boolean succeeded;

    @JsonProperty("message")
    private String message;

    @JsonProperty("errors")
    private boolean errors;

    @JsonProperty("data")
    private String data;
}

package com.bazaratech.seabaas.client.account.closure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountClosureResponseDto {
    private Value value;
    private String requestId;
    private String responseCode;
    private String errorMessage;
    private boolean hasError;
    private String responseDescription;



    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Value{

    }
}

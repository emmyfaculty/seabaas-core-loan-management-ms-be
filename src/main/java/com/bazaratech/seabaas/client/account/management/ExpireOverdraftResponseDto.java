package com.bazaratech.seabaas.client.account.management;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExpireOverdraftResponseDto {

    private Value value;

    private String requestId;

    private String errorMessage;

    private boolean hasError;

    private String responseCode;

    private String responseDescription;

    private long activityTime;

    private boolean isSuccess;



    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public class Value {

        private String accountNo;

        private double overDraftBalance;

        private double overDraftUsages;

        private double clearedBalance;
    }
}

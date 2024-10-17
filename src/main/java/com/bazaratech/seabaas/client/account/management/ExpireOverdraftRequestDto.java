package com.bazaratech.seabaas.client.account.management;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
@Builder
public class ExpireOverdraftRequestDto {

    @JsonProperty("accountNo")
    private String accountNo;
}

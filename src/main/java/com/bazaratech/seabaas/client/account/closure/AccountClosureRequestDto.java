package com.bazaratech.seabaas.client.account.closure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountClosureRequestDto {
    @JsonProperty("accountNo")
    private String accountNo;

    @JsonProperty("lastModifiedBy")
    private String lastModifiedBy;
}

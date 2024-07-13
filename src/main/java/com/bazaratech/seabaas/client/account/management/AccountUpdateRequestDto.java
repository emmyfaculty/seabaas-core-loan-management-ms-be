package com.bazaratech.seabaas.client.account.management;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountUpdateRequestDto {

    @JsonProperty("accountUuid")
    private String accountUuid;

    @JsonProperty("newAccountName")
    private String newAccountName;

    @JsonProperty("ledgerDescription")
    private String ledgerDescription;

    @JsonProperty("isProductLedger")
    private Boolean isProductLedger;

    @JsonProperty("isSystemEntry")
    private Boolean isSystemEntry;

    @JsonProperty("pnd")
    private Boolean pnd;

    @JsonProperty("pnc")
    private Boolean pnc;

    @JsonProperty("maximumAllowableBalance")
    private BigDecimal maximumAllowableBalance;

    @JsonProperty("minimumAllowableBalance")
    private BigDecimal minimumAllowableBalance;

    @JsonProperty("accountStatus")
    private String accountStatus;

    @JsonProperty("approvedBy")
    private String approvedBy;

    @JsonProperty("isLocked")
    private Boolean isLocked;

    @JsonProperty("accountType")
    private String accountType;

    @JsonProperty("overdraftLimit")
    private BigDecimal overdraftLimit;

}

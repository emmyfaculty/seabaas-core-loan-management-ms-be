package com.bazaratech.seabaas.client.account.management;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.Setter;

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

    @JsonProperty("approvedBy")
    private String approvedBy;

    @JsonProperty("isLocked")
    private Boolean isLocked;

    @JsonProperty("accountType")
    private String accountType;

    @JsonProperty("overdraftLimit")
    private BigDecimal overdraftLimit;

    @JsonProperty("hasOverDraft")
    private Boolean hasOverdraft;

    @JsonProperty("parentLedgerId")
    private String parentLedgerId;

    @JsonProperty("parentLedgerName")
    private String parentLedgerName;

    @JsonProperty("parentLedgerCode")
    private String parentLedgerCode;

    @JsonProperty("newProductCode")
    private String newProductCode;

    @JsonProperty("overDraftProductCode")
    private String overDraftProductCode;

}

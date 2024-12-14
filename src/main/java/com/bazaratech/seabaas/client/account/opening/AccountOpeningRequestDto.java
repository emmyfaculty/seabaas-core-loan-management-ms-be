package com.bazaratech.seabaas.client.account.opening;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountOpeningRequestDto {

    @JsonProperty("customerId")
    private String customerId;

    @JsonProperty("accountName")
    private String accountName;

    @JsonProperty("accountNo")
    private String accountNo;

    @JsonProperty("tenantId")
    private String tenantId;

    @JsonProperty("freezeCode")
    private String freezeCode;

    @JsonProperty("branchCode")
    private String branchCode;
/*
    @JsonProperty("requestId")
    private String requestId;
*/
    @JsonProperty("postedBy")
    private String postedBy;

    @JsonProperty("currencyCode")
    private String currencyCode;
/*
    @JsonProperty("subLedgerCode")
    private String subLedgerCode;

    @JsonProperty("parentLedgerCode")
    private String parentLedgerCode;
*/
    @JsonProperty("creditBalanceUpdateFrequency")
    private String creditBalanceUpdateFrequency;

    @JsonProperty("debitBalanceUpdateFrequency")
    private String debitBalanceUpdateFrequency;
/*
    @JsonProperty("isCollectionAccount")
    private boolean isCollectionAccount;
*/
    @JsonProperty("subLedgerId")
    private String subLedgerId;


    @JsonProperty("parentLedgerId")
    private String parentLedgerId;


    @JsonProperty("subLedgerCode")
    private String subLedgerCode;


    @JsonProperty("parentLedgerCode")
    private String parentLedgerCode;

/*
    @JsonProperty("subParentLedgerName")
    private String subParentLedgerName;

    @JsonProperty("parentLedgerName")
    private String parentLedgerName;
*/
    @JsonProperty("createdBy")
    private String createdBy;

    @JsonProperty("approvedBy")
    private String approvedBy;

    @JsonProperty("initiator")
    private String initiator;
/*
    @JsonProperty("isReplicate")
    private boolean isReplicate;

 */
    @JsonProperty("accountType")
    private String accountType;

    @JsonProperty("accountDescription")
    private String accountDescription;
/*
    @JsonProperty("isReplicable")
    private boolean isReplicable;

    @JsonProperty("isVault")
    private boolean isVault;

    @JsonProperty("offBalanceSheet")
    private boolean offBalanceSheet;

    @JsonProperty("availableToAllBranches")
    private boolean availableToAllBranches;
*/
    @JsonProperty("branchCodeOfInitiator")
    private String branchCodeOfInitiator;

    @JsonProperty("branchCodeOfApprover")
    private String branchCodeOfApprover;

    @JsonProperty("productCode")
    private String productCode;
/*
    @JsonProperty("isProductLedger")
    private boolean isProductLedger;

    @JsonProperty("isSystemEntryOnly")
    private boolean isSystemEntryOnly;

    @JsonProperty("isReplicated")
    private boolean isReplicated;

    @JsonProperty("referralCode")
    private String referralCode;
*/
    @JsonProperty("accountCategory")
    private BigDecimal accountCategory;
    @JsonProperty("dateApproved")
    private String dateApproved;

    @JsonProperty("minBalance")
    private BigDecimal minBalance;

    @JsonProperty("maxBalance")
    private BigDecimal maxBalance;

    @JsonProperty("maxDailyCredit")
    private BigDecimal maxDailyCredit;

    @JsonProperty("maxDailyDebit")
    private BigDecimal maxDailyDebit;

    @JsonProperty("maxOneTimeDebit")
    private BigDecimal maxOneTimeDebit;

    @JsonProperty("primaryRelationshipManager")
    private String primaryRelationshipManager;
}

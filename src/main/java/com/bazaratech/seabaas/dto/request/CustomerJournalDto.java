package com.bazaratech.seabaas.dto.request;

import java.math.BigDecimal;
import java.util.List;

import org.checkerframework.checker.units.qual.s;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Builder
@Data
public class CustomerJournalDto {

    private String requestId;
    private String currencyCode;
    private String initiatedBy;
    private String approvedBy;
    private String fcyCurrency;
    private int fcyAmount;
    private int lcyAmount;
    private int exchangeRate;
    private String loanContractId;
    private String initiatedByBranchCode;
    private String approvedByBranchCode;
    private String approvedDate;
    private String initiatedDate;
    private int multipleDebit;
    private String valueDate;
    private String reconciliationRemarks;
    private boolean isFuture;
    private boolean isCrossCurrency;
    private int transactionCategory;
    private int transactionSource;
    private int transactionSubSource;
    private String thirdPartySource;
    @JsonProperty("debitEntries")
    private List<DebitEntries> debitEntries;
    @JsonProperty("creditEntries")
    private List<CreditEntries> creditEntries;


    @Data
    @Builder
    public static class DebitEntries {
        private String debitAccountNumber;
        private String debitNarration;
        private BigDecimal debitAmount;

    }

    @Data
    @Builder
    public static class CreditEntries {
        private String creditAccountNumber;
        private String creditNarration;
        private BigDecimal creditAmount;
    }
}




package com.bazaratech.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class TransactionResponseBodyDto {

    @JsonProperty("value")
    private List<Transaction> transactions;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Transaction {

        private String accountNo;
        private String accountId;
        private String accountName;
        private String transactionStatus;
        private String customerId;
        private int accountCategory;
        private String transactionId;
        private BigDecimal transactionAmount;
        private String transactionType;
        private String tranDate;
        private String tranTime;
        private BigDecimal clearedBalanceAtTran;
        private BigDecimal clearedBalanceAfterTran;
        private BigDecimal unClearedBalanceAfterTran;
        private String currencyCode;
        private String requestId;
        private boolean isPosted;
        private String valueDate;
    }
}

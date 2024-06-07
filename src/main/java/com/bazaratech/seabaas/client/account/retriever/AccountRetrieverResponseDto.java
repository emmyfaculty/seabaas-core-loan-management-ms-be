package com.bazaratech.seabaas.client.account.retriever;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccountRetrieverResponseDto {
    private Double totalBalance;
    private AccountValue value;
    private String requestId;
    private String errorMessage;
    private String message;
    private String hasError;
    private String responseCode;
    private String responseDescription;
    private String isSuccess;


    @Getter
    @Setter
    public class AccountValue {
        private int accountId;
        private UUID accountUUID;
        private String accountName;
        private Double unClearedBalance;
        private Double clearedBalance;
        private Double lienAmount;
        private Double minBalance;
        private Double maxBalance;
        private Double maxDailyCredit;
        private Double maxDailyDebit;
        private Double maxOneTimeDebit;
    }
}



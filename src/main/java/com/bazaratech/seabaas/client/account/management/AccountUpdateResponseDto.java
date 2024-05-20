package com.bazaratech.seabaas.client.account.management;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccountUpdateResponseDto {
    private String requestId;
    private String errorMessage;
    private String message;
    private String hasError;
    private String responseCode;
    private String responseDescription;
    private String isSuccess;
    private AccountValue value;


    @Getter
    @Setter
    public class AccountValue {
        private String newAccountName;
        private String ledgerDescription;
        private Boolean isProductLedger;
        private Boolean isSystemEntry;
        private Boolean pnd;
        private Boolean pnc;
        private Double freezeCode;
        private Double maximumAllowableBalance;
        private Double minimumAllowableBalance;
        private String accountStatus;
        private Boolean isLocked;
        private Double overdraftLimit;
    }
}



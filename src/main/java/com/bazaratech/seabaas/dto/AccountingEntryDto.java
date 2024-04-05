package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountingEntryDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private AccountEventEnum accountEvent;
    private String productId;
    private LocalDateTime entryDate;
    private DebitLedger debitLedger;
    private CreditLedger creditLedger;

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DebitLedger {
        private UUID id;
        private String gl;
        private String ledgerName;
        private String type;
        private String accountNumber;
    }

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CreditLedger {
        private UUID id;
        private String gl;
        private String ledgerName;
        private String type;
        private String accountNumber;
    }
}


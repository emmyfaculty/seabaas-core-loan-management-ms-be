package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountingEntryDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private AccountEventEnum accountEvent;
    @JsonProperty("accountingEntryLedgerRequests")
    private List<Ledger> accountingEntryLedgers;

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Ledger {
        private UUID id;
        private String gl;
        private String ledgerName;
        private String type;
        private String accountNumber;
        private UUID accountUUID;
        private UUID parentLedgerId;
    }

}


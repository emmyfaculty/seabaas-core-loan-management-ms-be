package com.bazaratech.seabaas.util;

import com.bazaratech.seabaas.dto.AccountingEntryDto;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import java.util.List;
import java.util.Optional;

// Class for all the common utility functions
public class CommonUtil {

    public static Optional<AccountingEntryDto> findAccountingEntryByEventName(List<AccountingEntryDto> accountingEntries, final AccountEventEnum accountEvent) {
        return accountingEntries.stream()
                .filter(accountingEntry ->
                        accountingEntry.getAccountEvent().name().equalsIgnoreCase(accountEvent.name()))
                .findFirst();
    }
}

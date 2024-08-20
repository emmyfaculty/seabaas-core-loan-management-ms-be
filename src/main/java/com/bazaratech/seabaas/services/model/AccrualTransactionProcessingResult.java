package com.bazaratech.seabaas.services.model;

import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import lombok.*;

import java.util.List;


@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AccrualTransactionProcessingResult {

    TransactionJournalDto transactionJournal;
    JournalResponseStatus journalResponseStatus;
    List<TransactionJournalDto.DebitEntries> debitEntries;

    List<TransactionJournalDto.CreditEntries> creditEntries;
}

package co.peerless.seabaas.services.model;

import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;


@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AccrualTransactionProcessingResult {

    protected TransactionJournalDto transactionJournal;
    protected JournalResponseStatus journalResponseStatus;
    protected List<TransactionJournalDto.DebitEntries> debitEntries;

    protected List<TransactionJournalDto.CreditEntries> creditEntries;
}

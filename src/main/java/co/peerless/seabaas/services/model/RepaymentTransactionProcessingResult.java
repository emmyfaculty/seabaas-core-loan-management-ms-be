package co.peerless.seabaas.services.model;


import co.peerless.seabaas.dto.request.TransactionJournalDto;
import co.peerless.seabaas.dto.response.JournalResponseStatus;
import co.peerless.seabaas.enums.EODStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RepaymentTransactionProcessingResult {

    EODStatusEnum eodStatus;
    String eodMessage;
    JournalResponseStatus journalResponseStatus;
    TransactionJournalDto transactionJournal;

}

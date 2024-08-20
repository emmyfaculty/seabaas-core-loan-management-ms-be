package com.bazaratech.seabaas.services.model;


import com.bazaratech.seabaas.dto.request.TransactionJournalDto;
import com.bazaratech.seabaas.dto.response.JournalResponseStatus;
import com.bazaratech.seabaas.enums.EODStatusEnum;
import lombok.*;

import java.util.List;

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

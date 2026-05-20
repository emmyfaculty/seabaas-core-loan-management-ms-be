package co.peerless.seabaas.client.journal;

import co.peerless.seabaas.configs.FeignClientConfig;
import co.peerless.seabaas.dto.request.TransactionJournalDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "transaction-journal-api", url = "${client.integrations.transaction-journal-entry-creation-endpoint}", configuration = FeignClientConfig.class)
public interface TransactionJournalCreatorClient {

    @PostMapping(value = "${client.integrations.transaction-journal-entry-creation-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> createTransactionJournalEntry(@RequestBody TransactionJournalDto transactionJournalDto,
                                                         @RequestHeader("callerName") String callerName,
                                                         @RequestHeader("callerid") String callerId);
}


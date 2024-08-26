package com.bazaratech.seabaas.client.journal;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.request.JournalTransactionReversalDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "journal-reversal-api", url = "${client.integrations.transaction-journal-entry-creation-endpoint}", configuration = FeignClientConfig.class)
public interface JournalTransactionReversalClient {

    @PostMapping(value = "${client.integrations.journal-reversal-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> reverseJournalTransaction(@RequestBody JournalTransactionReversalDto journalTransactionReversalDto, @RequestHeader("Authorization") String token);
}

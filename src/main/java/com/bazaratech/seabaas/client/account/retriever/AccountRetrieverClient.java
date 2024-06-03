package com.bazaratech.seabaas.client.account.retriever;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;


@FeignClient(name = "account-api", url = "${client.integrations.customer-account-endpoint}", configuration = FeignClientConfig.class)
public interface AccountRetrieverClient {
    @GetMapping(value = "${client.integrations.customer-account-balance-uri}?AccountNumber={accountNo}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountRetrieverResponseDto> fetchAccountDetails(@PathVariable("accountNo") String accountNo, @RequestHeader("Authorization") String token);
}

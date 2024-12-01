package com.bazaratech.seabaas.client.account.retriever;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Feign Client interface for interacting with the "account-api" service.
 * <p>
 * This interface defines the contract for calling the external customer account service to retrieve account information such as account balances
 * The Feign client is configured using the {@link FeignClientConfig} class and communicates with the service at the
 * URL specified by the property {@code client.integrations.customer-account-endpoint}.
 * </p>
 **/
 @FeignClient(name = "account-api", url = "${client.integrations.customer-account-endpoint}", configuration = FeignClientConfig.class)
public interface AccountRetrieverClient {
    @GetMapping(value = "${client.integrations.customer-account-balance-uri}?AccountNumber={accountNo}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountRetrieverResponseDto> fetchAccountDetails(@PathVariable("accountNo") String accountNo, @RequestHeader("Authorization") String token);
}

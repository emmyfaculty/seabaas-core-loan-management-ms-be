package com.bazaratech.seabaas.client.account.closure;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Feign Client interface for interacting with the "account-closure-api" service.
 * <p>
 * This interface defines the contract for calling the external customer account service to close an account in CAMS
 * The Feign client is configured using the {@link FeignClientConfig} class and communicates with the service at the
 * URL specified by the property {@code client.integrations.customer-account-endpoint}.
 * </p>
 **/
@FeignClient(name = "account-closure-api" ,url = "${client.integrations.account-closure-endpoint}", configuration = FeignClientConfig.class)
public interface AccountClosureClient {
    @PutMapping(value = "${client.integrations.customer-account-closure-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountClosureResponseDto> closeAccount(@RequestBody AccountClosureRequestDto requestDto, @RequestHeader("Authorization") String token);
}

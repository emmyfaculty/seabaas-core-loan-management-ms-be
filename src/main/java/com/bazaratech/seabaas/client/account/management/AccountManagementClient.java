package com.bazaratech.seabaas.client.account.management;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Feign Client interface for interacting with the "account-management" service.
 * <p>
 * This interface defines the contract for calling the external service responsible for managing customer accounts
 * to perform operations such as updating account, or expiring overdraft.
 * The Feign client is configured using the {@link FeignClientConfig} class and communicates with the service at the
 * URL specified by the property {@code client.integrations.account-management-endpoint}.
 * </p>
 **/
 @FeignClient(name = "account-management", url = "${client.integrations.account-management-endpoint}", configuration = FeignClientConfig.class)
public interface AccountManagementClient {
    @PutMapping(value = "${client.integrations.update-account-management-uri}" , consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountUpdateResponseDto> updateAccount(@RequestBody AccountUpdateRequestDto requestDto, @RequestHeader("Authorization") String token);


    @PutMapping(value = "${client.integrations.expire-overdraft-uri}" , consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ExpireOverdraftResponseDto> expireOverdraft(@RequestBody ExpireOverdraftRequestDto requestDto, @RequestHeader("Authorization") String token);

    @PutMapping(value = "${client.integrations.customer-account-closure-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountClosureResponseDto> closeAccount(@RequestBody AccountClosureRequestDto requestDto, @RequestHeader("Authorization") String token);

}

package com.bazaratech.seabaas.client.account.fundsmanagement;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Feign Client interface for interacting with the "account-funds-management" service.
 * <p>
 * This interface defines the contract for calling the external service responsible for managing account
 * funds. The Feign client is configured using the {@link FeignClientConfig} class and communicates with
 * the service at the URL specified by the property {@code client.integrations.account-funds-management-endpoint}.
 * </p>
 **/
 @FeignClient(name = "account-funds-management", url = "${client.integrations.account-funds-management-endpoint}", configuration = FeignClientConfig.class)
public interface AccountFundsManagementClient {
    @PostMapping(value = "${client.integrations.place-lien-uri}" , consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<PlaceLienResponseDto> placeLien(@RequestBody PlaceLienRequestDto requestDto, @RequestHeader("Authorization") String token);


    @PostMapping(value = "${client.integrations.remove-lien-uri}" , consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<RemoveLienResponseDto> removeLien(@RequestBody RemoveLienRequestDto requestDto, @RequestHeader("Authorization") String token);

}

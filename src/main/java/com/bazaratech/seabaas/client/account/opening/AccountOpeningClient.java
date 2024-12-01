package com.bazaratech.seabaas.client.account.opening;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Feign Client interface for interacting with the "account-opening-api" service.
 * <p>
 * This interface defines the contract for calling the external account opening service.
 * The Feign client is configured using the {@link FeignClientConfig} class and communicates with the service at the
 * URL specified by the property {@code client.integrations.internal-account-opening-endpoint}.
 * </p>
 **/
 @FeignClient(name = "account-opening-api", url = "${client.integrations.internal-account-opening-endpoint}", configuration = FeignClientConfig.class)
public interface AccountOpeningClient {
    @PostMapping(value = "${client.integrations.internal-account-opening-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountOpeningResponseDto> openInternalAccount(@RequestBody AccountOpeningRequestDto requestDto,@RequestHeader("Authorization") String token);
}

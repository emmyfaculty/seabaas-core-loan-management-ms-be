package com.bazaratech.seabaas.client.account.opening;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "account-opening-api", url = "${client.integrations.internal-account-opening-endpoint}", configuration = FeignClientConfig.class)
public interface AccountOpeningClient {
    @PostMapping(value = "${client.integrations.internal-account-opening-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountOpeningResponseDto> openInternalAccount(@RequestBody AccountOpeningRequestDto requestDto,@RequestHeader("Authorization") String token);
}

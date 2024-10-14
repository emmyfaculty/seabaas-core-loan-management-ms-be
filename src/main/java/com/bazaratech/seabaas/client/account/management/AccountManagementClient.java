package com.bazaratech.seabaas.client.account.management;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;


@FeignClient(name = "account-management", url = "${client.integrations.account-management-endpoint}", configuration = FeignClientConfig.class)
public interface AccountManagementClient {
    @PutMapping(value = "${client.integrations.update-account-management-uri}" , consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountUpdateResponseDto> updateAccount(@RequestBody AccountUpdateRequestDto requestDto, @RequestHeader("Authorization") String token);


    @PutMapping(value = "${client.integrations.expire-overdraft-uri}" , consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ExpireOverdraftResponseDto> expireOverdraft(@RequestBody ExpireOverdraftRequestDto requestDto, @RequestHeader("Authorization") String token);

}

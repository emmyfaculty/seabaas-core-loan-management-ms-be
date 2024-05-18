package com.bazaratech.seabaas.client.account.management;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;


@FeignClient(name = "account-management", url = "${client.integrations.account-management-endpoint}", configuration = FeignClientConfig.class)
public interface AccountManagementClient {
    @GetMapping(value = "${client.integrations.update-account-management-uri}?AccountNumber={accountNo}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountRetrieverResponseDto> fetchAccountDetails(@PathVariable("accountNo") String accountNo);
}

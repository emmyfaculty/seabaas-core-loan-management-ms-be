package com.bazaratech.seabaas.client.account;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "account-api", url = "${client.integrations.customer-account-endpoint}", configuration = FeignClientConfig.class)
public interface AccountRetrieverClient {
    @GetMapping(value = "${client.integrations.customer-account-endpoint}/Accounts/DoBalanceEnquiryByAccountNo?AccountNumber={accountNo}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AccountResponseDto> fetchAccountDetails(@PathVariable("accountNo") String accountNo);
}

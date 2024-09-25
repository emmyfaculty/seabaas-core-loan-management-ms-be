package com.bazaratech.seabaas.client.account.balances;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;


@FeignClient(name = "account-balances", url = "${client.integrations.customer-account-endpoint}", configuration = FeignClientConfig.class)
public interface OpeningAndCloseingBalanceClient {
    @GetMapping(value = "${client.integrations.opening-and-closing-balance-uri}?AccountNumber={accountNo}&StartDate={startDate}&EndDate={endDate}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<OpeningAndClosingBalanceDto> fetchAccountDetails(@PathVariable("accountNo") String accountNo, @PathVariable("startDate") String startDate, @PathVariable("endDate") String endDate, @RequestHeader("Authorization") String token);
}

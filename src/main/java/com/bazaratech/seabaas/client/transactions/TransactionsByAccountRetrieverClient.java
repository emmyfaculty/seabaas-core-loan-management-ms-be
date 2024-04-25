package com.bazaratech.seabaas.client.transactions;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.response.TransactionResponseBodyDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;


@FeignClient(name = "fetch-transactions-api", url = "${client.integrations.transaction-enquiries-endpoint}", configuration = FeignClientConfig.class)
public interface TransactionsByAccountRetrieverClient {
    @GetMapping(value = "${client.integrations.fetch-transactions-by-date-uri}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TransactionResponseBodyDto> fetchAllTransactionsByAccountIdAndTransactionType(@RequestParam("StartDate") String startDate, @RequestParam("EndDate") String endDate,
                                                                                                 @RequestParam("AccountNo") String accountNo, @RequestParam("TransactionType") String transactionType, @RequestHeader("Authorization") String token);
}

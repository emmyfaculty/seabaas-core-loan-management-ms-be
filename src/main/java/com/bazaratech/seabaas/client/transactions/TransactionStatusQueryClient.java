package com.bazaratech.seabaas.client.transactions;

import com.bazaratech.seabaas.dto.response.TransactionResponseBodyDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.FeignClientsConfiguration;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "transaction-status-query-api", url = "${client.integrations.transaction-enquiries-endpoint}", configuration = FeignClientsConfiguration.class)
public interface TransactionStatusQueryClient {
    @GetMapping(value = "${client.integrations.transaction-status-query-uri}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TransactionResponseBodyDto> getTransactionByRequestId(@RequestParam("RequestId") String requestId);

}

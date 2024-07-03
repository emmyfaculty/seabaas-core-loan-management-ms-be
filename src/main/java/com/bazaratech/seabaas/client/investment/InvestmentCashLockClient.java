package com.bazaratech.seabaas.client.investment;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "investment-cash-lock-api", url = "${client.integrations.investment-collateral-lock-endpoint}", configuration = FeignClientConfig.class)
public interface InvestmentCashLockClient {

    @PostMapping(value = "${client.integrations.investment-collateral-lock-uri}/{investmentBookingId}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<InvestmentLockResponseDto> investmentCashLock(@PathVariable("investmentBookingId") UUID investmentBookingId, @RequestHeader("Authorization") String token);
}


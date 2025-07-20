package com.bazaratech.seabaas.client.fiscalperiod;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.request.FiscalPolicyDateRequest;
import com.bazaratech.seabaas.dto.response.BusinessDayInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;


@FeignClient(name = "fiscal-period-api", url = "${client.integrations.fiscal-period-endpoint}", configuration = FeignClientConfig.class)
public interface FiscalPeriodClient {
    @PostMapping(value = "${client.integrations.date-info-count-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<FiscalPeriodResponseDto> fiscalPeriodByDateCount(@RequestBody FiscalPeriodRequestDto request, @RequestHeader("Authorization") String token);


    @PostMapping(value = "${client.integrations.date-info-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<BusinessDayInfo> fiscalPeriodByDate(@RequestBody Object request, @RequestHeader("Authorization") String token);
}
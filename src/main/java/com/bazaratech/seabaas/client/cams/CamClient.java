package com.bazaratech.seabaas.client.cams;

import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodRequestDto;
import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodResponseDto;
import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.response.BusinessDayInfo;
import com.bazaratech.seabaas.dto.response.EocDateChangeResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;


@FeignClient(name = "cams-api", url = "${client.integrations.cams-endpoint}", configuration = FeignClientConfig.class)
public interface CamClient {
    @GetMapping(value = "${client.integrations.cams-get-business-date-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<EocDateChangeResponse> getBusinessDate();
}
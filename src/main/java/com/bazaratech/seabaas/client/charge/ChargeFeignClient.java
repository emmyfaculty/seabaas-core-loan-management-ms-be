package com.bazaratech.seabaas.client.charge;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "charge-api", url = "${client.integrations.fetch-chargeAndTaxes-endpoint}", configuration = FeignClientConfig.class)
public interface ChargeFeignClient {
    @GetMapping(value = "${client.integrations.fetch-charge-uri}/{chargeId}/entities",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ChargeResponseBodyDto> fetchChargeDetails(@PathVariable("chargeId") String chargeId, @RequestHeader("Authorization") String accessToken);
}

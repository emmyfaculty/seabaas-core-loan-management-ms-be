package com.bazaratech.seabaas.client.tax;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "tax-api", url = "${client.integrations.fetch-chargeAndTaxes-endpoint}", configuration = FeignClientConfig.class)
public interface TaxFeignClient {
    @GetMapping(value = "${client.integrations.fetch-tax-uri}/{taxId}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TaxResponseBodyDto> fetchTaxDetails(@PathVariable("taxId") String taxId, @RequestHeader("Authorization") String accessToken);
}

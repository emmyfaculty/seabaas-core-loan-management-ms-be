package com.bazaratech.seabaas.client.casa;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;


@FeignClient(name = "casa-product-api", url = "${client.integrations.casa-product-endpoint}", configuration = FeignClientConfig.class)
public interface CasaProductRetrieverClient {
    @GetMapping(value = "${client.integrations.casa-product-retriver-uri}?id={productId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<CasaProductResponseDto> fetchCasaProductDetails(@PathVariable("productId") String productId, @RequestHeader("Authorization") String token);
}

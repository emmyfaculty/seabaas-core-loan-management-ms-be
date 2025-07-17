package com.bazaratech.seabaas.client.product;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.IndividualObligorResponse;
import com.bazaratech.seabaas.dto.ObligorLimitResponseDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "product-api", url = "${client.integrations.fetch-product-endpoint}", configuration = FeignClientConfig.class)
public interface ProductRetrieverClient {
    @GetMapping(value = "${client.integrations.fetch-product-uri}/{productId}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ProductResponseDto> fetchProductDetails(@PathVariable("productId") UUID productId);

    @GetMapping(value = "${client.integrations.fetch-obligor-limit-uri}/{customerCategory}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ObligorLimitResponseDto> fetchObligorLimitDetails(@PathVariable("customerCategory") String customerCategory, @RequestHeader("Authorization")  String token);

    @GetMapping(value = "${client.integrations.fetch-individual-obligor-limit-uri}/{customerId}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<IndividualObligorResponse> fetchIndividualObligorLimitDetails(@PathVariable("customerCategory") String customerId, @RequestHeader("Authorization")  String token);
}

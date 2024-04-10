package com.bazaratech.seabaas.QATest;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "getProduct-api", url = "${client.integrations.fetch-product-endpoint}", configuration = FeignClientConfig.class)
public interface ProductsRetrieverClient {
    @GetMapping(value = "/api/products/getallproducts",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ProductArrayResponse> fetchProducts(@RequestParam("Page") int page, @RequestParam("PageSize") int size);
}

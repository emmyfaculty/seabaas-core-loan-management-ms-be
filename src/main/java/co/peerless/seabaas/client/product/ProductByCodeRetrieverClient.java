package co.peerless.seabaas.client.product;

import co.peerless.seabaas.configs.FeignClientConfig;
import co.peerless.seabaas.dto.ProductByCodeResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "product-by-code-api", url = "${client.integrations.fetch-product-by-code-endpoint}", configuration = FeignClientConfig.class)
public interface ProductByCodeRetrieverClient {

    @GetMapping(value = "${client.integrations.fetch-product-by-code-uri}/{productCode}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ProductByCodeResponseDto> fetchProductByProductCode(@PathVariable("productCode") String productCode);
}

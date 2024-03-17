package com.bazaratech.seabaas.client.auth;

import com.bazaratech.seabaas.client.product.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "auth-api", url = "https://retailcore-auth-api.dev.bepeerless.co/api/v1", configuration = FeignClientConfig.class)
public interface AuthTokenValidator {
    @PostMapping(value = "/auth/token/verify/", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TokenValidatorResponse> validateAuthToken(@RequestBody TokenValidatorRequest request);
}

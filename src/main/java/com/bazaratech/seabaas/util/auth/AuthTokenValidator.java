package com.bazaratech.seabaas.util.auth;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "AuthTokenValidatorService", url = "https://retailcore-auth-api.dev.bepeerless.co", path = "")
public interface AuthTokenValidator {
    @PostMapping("/api/v1/doc/#/auth/auth_token_verify_create")
    ResponseEntity<TokenValidatorResponse> validateAuthToken(@RequestBody String request);
}

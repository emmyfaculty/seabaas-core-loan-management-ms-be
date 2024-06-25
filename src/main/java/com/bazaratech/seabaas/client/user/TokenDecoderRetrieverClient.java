package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "user-decode-api", url = "${client.integrations.auth-service-endpoint}", configuration = FeignClientConfig.class)
public interface TokenDecoderRetrieverClient {
    @PostMapping(value = "${client.integrations.token-decode-uri}/",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<UserProfileDto> decodeLoginToken(@RequestBody DecodeDto tokenDto, @RequestHeader("Authorization") String token, @RequestHeader("ServiceKey") String serviceKey);
}

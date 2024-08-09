package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "fetch-users-by-permission-api", url = "${client.integrations.auth-service-endpoint}", configuration = FeignClientConfig.class)
public interface FetchAllUsersByPermissionClient {
    @GetMapping(value = "${client.integrations.fetch-users-by-permission-uri}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<JsonNode> fetchAllUsersByPermission(@RequestParam("page_size") int page_size, @RequestParam("permissions") String permissions, @RequestHeader("Authorization") String token, @RequestHeader("ServiceKey") String serviceKey);
}

package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "fetch-users-by-permission-api", url = "${client.integrations.auth-service-endpoint}", configuration = FeignClientConfig.class)
public interface FetchAllUsersByPermissionClient {
    @PostMapping(value = "${client.integrations.fetch-users-by-permission-uri}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<List<UserProfileDto>> fetchAllUsersByPermission(@RequestParam("permissions") String permissions, @RequestHeader("Authorization") String token);
}

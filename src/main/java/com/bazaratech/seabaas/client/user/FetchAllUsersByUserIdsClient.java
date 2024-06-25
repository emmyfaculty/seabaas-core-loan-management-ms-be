package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import com.bazaratech.seabaas.dto.response.UsersResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "fetch-users-by-userIds-api", url = "${client.integrations.auth-service-endpoint}", configuration = FeignClientConfig.class)
public interface FetchAllUsersByUserIdsClient {
    @GetMapping(value = "${client.integrations.fetch-users-by-userId-uri}",produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<UsersResponseDto> fetchAllUsersByUserIDs(@RequestParam("id") String userIds, @RequestHeader("Authorization") String token, @RequestHeader("ServiceKey") String serviceKey);
}

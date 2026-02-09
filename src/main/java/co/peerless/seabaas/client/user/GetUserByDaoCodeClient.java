package co.peerless.seabaas.client.user;

import co.peerless.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "get-user-by-dao-code-api", url = "${client.integrations.auth-service-endpoint}", configuration = FeignClientConfig.class)
public interface GetUserByDaoCodeClient {
    @GetMapping(value = "${client.integrations.fetch-users-by-dao-code-uri}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<UserByDaoCodeResponseDto> getUserByDaoCode(
            @RequestParam("dao_code") String daoCode,
            @RequestHeader("Authorization") String token,
            @RequestHeader("ServiceKey") String serviceKey
    );
}

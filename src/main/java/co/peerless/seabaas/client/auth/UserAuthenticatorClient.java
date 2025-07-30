package co.peerless.seabaas.client.auth;

import co.peerless.seabaas.configs.FeignClientConfig;
import co.peerless.seabaas.dto.request.UserLoginDto;
import co.peerless.seabaas.dto.response.UserAuthResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "user-auth-api", url = "${client.integrations.auth-service-endpoint}", configuration = FeignClientConfig.class)
public interface UserAuthenticatorClient {
    @PostMapping(value = "${client.integrations.auth-login-uri}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<UserAuthResponseDto> getAccessToken(@RequestBody UserLoginDto userLoginDto);
}

package com.bazaratech.seabaas.client.auth;

import com.bazaratech.seabaas.dto.request.UserLoginDto;
import com.bazaratech.seabaas.dto.response.UserAuthResponseDto;
import com.bazaratech.seabaas.exceptions.AuthenticationException;
import com.bazaratech.seabaas.util.Constants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class SystemUserAuthenticationService {

    @Value("${credentials.system-account.username}")
    private String system_account_username;
    @Value("${credentials.system-account.password}")
    private String system_account_password;
    private ConcurrentHashMap<String, String> systemAccountAccessTokenMap = new ConcurrentHashMap<>();
    private String SYSTEM_ACCOUNT = "systemAc";

    private final UserAuthenticatorClient userAuthenticatorClient;
    private final AuthTokenValidatorClient authTokenValidatorClient;

    public SystemUserAuthenticationService(UserAuthenticatorClient userAuthenticatorClient, AuthTokenValidatorClient authTokenValidatorClient) {
        this.userAuthenticatorClient = userAuthenticatorClient;
        this.authTokenValidatorClient = authTokenValidatorClient;
    }

    public String getSystemUserToken() {
        TokenValidatorRequest tokenRequest = new TokenValidatorRequest();
        tokenRequest.setToken(systemAccountAccessTokenMap.get(SYSTEM_ACCOUNT));
        if (systemAccountAccessTokenMap.get(SYSTEM_ACCOUNT) == null ||
                !isTokenInvalid(authTokenValidatorClient.validateAuthToken(tokenRequest, Constants.MODULE_NAME))) {
            ResponseEntity<UserAuthResponseDto> response;
            try {
                UserLoginDto userLoginDto = UserLoginDto.builder()
                        .email(system_account_username)
                        .password(system_account_password)
                        .build();
                ResponseEntity<UserAuthResponseDto> responseEntity = userAuthenticatorClient.getAccessToken(userLoginDto);
                UserAuthResponseDto authResponse = responseEntity.getBody();
                systemAccountAccessTokenMap.put(SYSTEM_ACCOUNT, authResponse.getAccess());
            } catch (Exception e) {
                log.error("CommonUtil | getSystemUserToken | Exception occurred while authenticating system account user | Exception: {}", e.getLocalizedMessage());
                throw new AuthenticationException(String.format("Exception occurred while authenticating system account user. Exception: %s", e.getLocalizedMessage()));
            }
        }
        return systemAccountAccessTokenMap.get(SYSTEM_ACCOUNT);
    }

    public boolean isTokenInvalid(ResponseEntity<TokenValidatorResponse> response) {
        return response != null && response.getStatusCode().equals(HttpStatusCode.valueOf(200));
    }
}

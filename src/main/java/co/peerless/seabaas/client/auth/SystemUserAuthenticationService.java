package co.peerless.seabaas.client.auth;

import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.request.UserLoginDto;
import co.peerless.seabaas.dto.response.UserAuthResponseDto;
import co.peerless.seabaas.exceptions.AuthenticationException;
import co.peerless.seabaas.util.Constants;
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
    private ConcurrentHashMap<String, UserProfileDto> systemAccountProfileMap = new ConcurrentHashMap<>();
    private String SYSTEM_ACCOUNT = "systemAc";

    private final UserAuthenticatorClient userAuthenticatorClient;
    private final AuthTokenValidatorClient authTokenValidatorClient;
    private final RetrieveUserDetailsService retrieveUserDetailsService;


    public SystemUserAuthenticationService(UserAuthenticatorClient userAuthenticatorClient, AuthTokenValidatorClient authTokenValidatorClient, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.userAuthenticatorClient = userAuthenticatorClient;
        this.authTokenValidatorClient = authTokenValidatorClient;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    public String getSystemUserToken() {
        TokenValidatorRequest tokenRequest = new TokenValidatorRequest();
        tokenRequest.setToken(systemAccountAccessTokenMap.get(SYSTEM_ACCOUNT));
        // Refresh token if we don't have one cached or the existing one is invalid/expired
        boolean shouldRefreshToken = systemAccountAccessTokenMap.get(SYSTEM_ACCOUNT) == null;
        
        if (!shouldRefreshToken) {
            try {
                ResponseEntity<TokenValidatorResponse> validationResponse = authTokenValidatorClient.validateAuthToken(tokenRequest, Constants.MODULE_NAME);
                shouldRefreshToken = isTokenInvalid(validationResponse);
            } catch (Exception e) {
                log.warn("SystemUserAuthenticationService | getSystemUserToken | Exception occurred while validating token: {}", e.getMessage());
                shouldRefreshToken = true; // Treat exception as invalid token, refresh it
            }
        }
        
        if (shouldRefreshToken) {
            try {
                UserLoginDto userLoginDto = UserLoginDto.builder()
                        .email(system_account_username)
                        .password(system_account_password)
                        .build();
                ResponseEntity<UserAuthResponseDto> responseEntity = userAuthenticatorClient.getAccessToken(userLoginDto);
                UserAuthResponseDto authResponse = responseEntity.getBody();

                DecodeDto decodeDto = new DecodeDto();
                decodeDto.setToken(authResponse.getAccess());

                UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, authResponse.getAccess());

                systemAccountAccessTokenMap.put(SYSTEM_ACCOUNT, authResponse.getAccess());
                systemAccountProfileMap.put(SYSTEM_ACCOUNT, userProfile);
            } catch (Exception e) {
                log.error("CommonUtil | getSystemUserToken | Exception occurred while authenticating system account user | Exception: {}", e.getLocalizedMessage());
                throw new AuthenticationException(String.format("Exception occurred while authenticating system account user. Exception: %s", e.getLocalizedMessage()));
            }
        }

        return systemAccountAccessTokenMap.get(SYSTEM_ACCOUNT);
    }

    public UserProfileDto getSystemUserProfile() {
        return systemAccountProfileMap.get(SYSTEM_ACCOUNT);
    }

    public boolean isTokenInvalid(ResponseEntity<TokenValidatorResponse> response) {
        // Token is considered invalid if response is null or status is not 200
        return response == null || !response.getStatusCode().equals(HttpStatusCode.valueOf(200));
    }
}

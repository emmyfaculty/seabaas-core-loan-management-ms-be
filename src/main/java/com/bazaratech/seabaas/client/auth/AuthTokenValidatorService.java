package com.bazaratech.seabaas.client.auth;

import com.bazaratech.seabaas.constants.Constants;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
public class AuthTokenValidatorService {

    private final AuthTokenValidator authTokenValidator;

    public AuthTokenValidatorService(AuthTokenValidator authTokenValidator) {
        this.authTokenValidator = authTokenValidator;
    }

    public TokenValidatorResponse validateAuthToken(String token){
        TokenValidatorRequest request = new TokenValidatorRequest();
        request.setToken(token);
        ResponseEntity<TokenValidatorResponse> response;
        try {
            response = authTokenValidator.validateAuthToken(request, Constants.MODULE_NAME);
        }catch (Exception e){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        return response.getBody();
    }

    public boolean isTokenInvalid(String token) {
        //---- ENABLED PERMANENTLY -----

        TokenValidatorResponse response = validateAuthToken(token, Constants.MODULE_NAME);

        return response != null && "token_not_valid".equalsIgnoreCase(response.getCode());
    }
}

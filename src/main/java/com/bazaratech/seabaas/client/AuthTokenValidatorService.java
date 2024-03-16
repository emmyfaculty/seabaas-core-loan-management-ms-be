package com.bazaratech.seabaas.client;

import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.google.gson.Gson;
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
        ResponseEntity<TokenValidatorResponse> response = null;
        try {
            response = authTokenValidator.validateAuthToken(request);
        }catch (Exception e){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        return response.getBody();
    }

    public boolean isTokenInvalid(String token) {
        //---- DISABLED TEMPORARY -----
        /*
        TokenValidatorResponse response = validateAuthToken(token);

        return response != null && "token_not_valid".equalsIgnoreCase(response.getCode());

         */
        return false;
    }
}

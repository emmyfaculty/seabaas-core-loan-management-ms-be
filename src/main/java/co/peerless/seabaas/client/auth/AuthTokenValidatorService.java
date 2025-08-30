package co.peerless.seabaas.client.auth;

import co.peerless.seabaas.exceptions.UnAuthorizedAccess;
import co.peerless.seabaas.util.Constants;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
public class AuthTokenValidatorService {

    private final AuthTokenValidatorClient authTokenValidatorClient;

    public AuthTokenValidatorService(AuthTokenValidatorClient authTokenValidatorClient) {
        this.authTokenValidatorClient = authTokenValidatorClient;
    }

    public TokenValidatorResponse validateAuthToken(String token){
        TokenValidatorRequest request = new TokenValidatorRequest();
        request.setToken(token);
        ResponseEntity<TokenValidatorResponse> response;
        try {
            response = authTokenValidatorClient.validateAuthToken(request, Constants.MODULE_NAME);
        }catch (Exception e){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        return response.getBody();
    }

    public boolean isTokenInvalid(ResponseEntity<TokenValidatorResponse> response) {
        return response != null && response.getStatusCode().equals(HttpStatusCode.valueOf(200));
    }
}

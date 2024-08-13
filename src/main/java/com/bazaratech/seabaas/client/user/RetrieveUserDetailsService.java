package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import com.bazaratech.seabaas.util.Constants;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
public class RetrieveUserDetailsService {

    private final TokenDecoderRetrieverClient tokenDecoderRetrieverClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public RetrieveUserDetailsService(TokenDecoderRetrieverClient tokenRetrieverClient) {
        this.tokenDecoderRetrieverClient = tokenRetrieverClient;
    }

    public UserProfileDto decodeTokenToUserDetails(DecodeDto decodeDto, String token) {
        token = "Bearer " + token;
        log.info("access token: {}", token);
        ResponseEntity<UserProfileDto> response = tokenDecoderRetrieverClient.decodeLoginToken(decodeDto, token, Constants.MODULE_NAME);

        UserProfileDto userProfile;
        if (response.getStatusCode().is2xxSuccessful()) {
            if (response.getBody() != null) {
                userProfile = response.getBody();
                if (userProfile.getUsername() == null || userProfile.getUsername().isEmpty()) {
                    userProfile.setUsername(
                            userProfile.getEmail() != null ?
                                    userProfile.getEmail() :
                                    String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                }
                return userProfile;
            } else {
                throw new UnProcessableEntityException("Unable to decode the provided token");
            }
        } else if (response.getStatusCode().is4xxClientError()) {
            throw new UnAuthorizedAccess("Invalid or expired token");
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }
}

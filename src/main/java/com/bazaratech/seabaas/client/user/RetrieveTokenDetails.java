package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnProcessableEntityException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
public class RetrieveTokenDetails {

    private final TokenDecoderRetrieverClient tokenDecoderRetrieverClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public RetrieveTokenDetails(TokenDecoderRetrieverClient tokenRetrieverClient) {
        this.tokenDecoderRetrieverClient = tokenRetrieverClient;
    }

    public UserProfileDto decodeUserToken(DecodeDto decodeDto, String token) {
        token = "Bearer " + token;
        log.info("access token: {}", token);
        ResponseEntity<UserProfileDto> response = tokenDecoderRetrieverClient.decodeLoginToken(decodeDto);

        if (response.getStatusCode().is2xxSuccessful())
            if (response.getBody() != null) {
                return response.getBody();
            } else {
                throw new UnProcessableEntityException("Unable to decode the provided token");
            }
        else if (response.getStatusCode().is4xxClientError()) {
            throw new NotFoundException("No user details available for the provided auth token");
        } else {
            throw new InternalErrorException("Oops! An error occurred while processing your request. Kindly contact systems administrator");
        }
    }
}

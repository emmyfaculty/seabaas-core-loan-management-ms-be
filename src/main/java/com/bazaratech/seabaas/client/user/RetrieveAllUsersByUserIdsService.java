package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.bazaratech.seabaas.util.Constants;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

import static com.bazaratech.seabaas.util.CommonUtil.prependBearerToAccessToken;

@Service
@Slf4j
public class RetrieveAllUsersByUserIdsService {

    private final FetchAllUsersByUserIdsClient fetchAllUsersByUserIdsClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public RetrieveAllUsersByUserIdsService(FetchAllUsersByUserIdsClient fetchAllUsersByUserIdsClient,
                                            final ObjectMapper objectMapper) {
        this.fetchAllUsersByUserIdsClient = fetchAllUsersByUserIdsClient;
        this.objectMapper = objectMapper;
    }

    public UserProfileDto[] fetchAllUsersByUsersIds(String userIds, String token) {
        log.info("FetchAllUsersByUserIdsClient | fetchAllUsersByUsersIds | fetch all user with userId(s): {}", userIds);
        token = prependBearerToAccessToken(token);
        log.info("access token: {}", token);
        ResponseEntity<JsonNode> response = fetchAllUsersByUserIdsClient.fetchAllUsersByUserIDs(userIds, token, Constants.MODULE_NAME);
        try {
            if (response.getStatusCode().is2xxSuccessful()) {
                if (response.getBody() != null && response.getBody().has("data")) {
                    String data = response.getBody().get("data").toString();
                    UserProfileDto[] users = objectMapper.readValue(data, UserProfileDto[].class);
                    return Arrays.stream(users).filter(userProfileDto -> !userProfileDto.getIs_superuser() &&
                                    userProfileDto.getIs_active())
                            .toArray(UserProfileDto[]::new);
                }
            } else if (response.getStatusCode().is4xxClientError()) {
                log.error("FetchAllUsersByUserIdsClient | fetchAllUsersByUsersIds | Invalid or expired token");
            }
        } catch (Exception exception) {
            log.error("Oops! An error occurred while processing your request for fetching users: Exception detail: {}" , exception.getLocalizedMessage());
        }
        return null;
    }

    public  UserProfileDto getUserByUserId(String userId, String token){
        log.info("FetchAllUsersByUserIdsClient | getUserByUserId | fetch user with userId(s): {}", userId);
        token = prependBearerToAccessToken(token);
        log.info("access token: {}", token);
        ResponseEntity<JsonNode> response = fetchAllUsersByUserIdsClient.getUserByUserId(userId, token, Constants.MODULE_NAME);
        try {
            if (response.getStatusCode().is2xxSuccessful()) {
                if (response.getBody() != null && response.getBody().has("data")) {
                    String data = response.getBody().get("data").toString();
                    UserProfileDto user = objectMapper.readValue(data, UserProfileDto.class);

                    if (!user.getIs_superuser() && user.getIs_active()) {
                        return user;
                    }
                }
            } else if (response.getStatusCode().is4xxClientError()) {
                log.error("FetchUserByUserIdClient | fetchUserByUserId | Invalid or expired token");
            }
        } catch (Exception exception) {
            log.error("Oops! An error occurred while processing your request for fetching user: Exception detail: {}",
                    exception.getLocalizedMessage());
        }
        return null;

    }
}
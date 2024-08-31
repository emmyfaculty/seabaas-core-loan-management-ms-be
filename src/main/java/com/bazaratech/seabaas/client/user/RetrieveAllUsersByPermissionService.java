package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.bazaratech.seabaas.util.Constants;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

import static com.bazaratech.seabaas.util.CommonUtil.prependBearerToAccessToken;

@Service
@Slf4j
public class RetrieveAllUsersByPermissionService {

    private final FetchAllUsersByPermissionClient fetchAllUsersByPermissionClient;
    private ObjectMapper objectMapper;

    @Autowired
    public RetrieveAllUsersByPermissionService(FetchAllUsersByPermissionClient fetchAllUsersByPermissionClient,
                                               final ObjectMapper objectMapper) {
        this.fetchAllUsersByPermissionClient = fetchAllUsersByPermissionClient;
        this.objectMapper = objectMapper;
    }

    public UserProfileDto[] fetchAllUsersByPermission(String permissions, String token) {
        log.info("RetrieveAllUsersByPermissionService | fetchAllUsersByPermission | fetch all user with permission(s): {}", permissions);
        token = prependBearerToAccessToken(token);
        log.info("access token: {}", token);
        try {
            int page_size = 100;
            ResponseEntity<JsonNode> response = fetchAllUsersByPermissionClient.fetchAllUsersByPermission(page_size, permissions, token, Constants.MODULE_NAME);

            if (response.getStatusCode().is2xxSuccessful()) {
                if (response.getBody() != null) {
                    String result = response.getBody().get("data").get("results").toString();
                    UserProfileDto[] users = objectMapper.readValue(result, UserProfileDto[].class);
                    return Arrays.stream(users).filter(userProfileDto -> !Boolean.TRUE.equals(userProfileDto.getIs_superuser()) &&
                                    userProfileDto.getIs_active() && !userProfileDto.getIs_locked())
                            .toArray(UserProfileDto[]::new);
                }
            } else if (response.getStatusCode().is4xxClientError()) {
                throw new UnAuthorizedAccess("Invalid or expired token");
            }
        } catch (Exception exception) {
            log.error("Oops! An error occurred while processing your request for fetching users: Exception detail: {}" , exception.getLocalizedMessage());
        }
        return null;
    }
}
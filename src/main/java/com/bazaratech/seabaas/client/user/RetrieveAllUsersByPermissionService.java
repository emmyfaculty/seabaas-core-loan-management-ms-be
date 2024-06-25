package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.constants.Constants;
import com.bazaratech.seabaas.dto.response.UsersResponseDto;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.bazaratech.seabaas.util.CommonUtil.prependBearerToAccessToken;

@Service
@Slf4j
public class RetrieveAllUsersByPermissionService {

    private final FetchAllUsersByPermissionClient fetchAllUsersByPermissionClient;

    @Autowired
    public RetrieveAllUsersByPermissionService(FetchAllUsersByPermissionClient fetchAllUsersByPermissionClient) {
        this.fetchAllUsersByPermissionClient = fetchAllUsersByPermissionClient;
    }

    public List<UserProfileDto> fetchAllUsersByPermission(String permissions, String token) {
        log.info("RetrieveAllUsersByPermissionService | fetchAllUsersByPermission | fetch all user with permission(s): {}", permissions);
        token = prependBearerToAccessToken(token);
        log.info("access token: {}", token);
        try {
            ResponseEntity<UsersResponseDto> response = fetchAllUsersByPermissionClient.fetchAllUsersByPermission(permissions, token, Constants.MODULE_NAME);

            if (response.getStatusCode().is2xxSuccessful()) {
                if (response.getBody() != null) {
                    return response.getBody().getUsers();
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
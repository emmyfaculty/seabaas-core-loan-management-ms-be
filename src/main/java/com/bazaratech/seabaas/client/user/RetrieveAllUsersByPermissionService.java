package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class RetrieveAllUsersByPermissionService {

    private final FetchAllUsersByPermissionClient fetchAllUsersByPermissionClient;

    @Autowired
    public RetrieveAllUsersByPermissionService(FetchAllUsersByPermissionClient fetchAllUsersByPermissionClient) {
        this.fetchAllUsersByPermissionClient = fetchAllUsersByPermissionClient;
    }

    public List<UserProfileDto> fetchAllUsersByPermission(String permissions, String token) {
        //token = "Bearer " + token;
        log.info("RetrieveAllUsersByPermissionService | fetchAllUsersByPermission | fetch all user with permission(s): {}", permissions);
        log.info("access token: {}", token);
        try {
            ResponseEntity<List<UserProfileDto>> response = fetchAllUsersByPermissionClient.fetchAllUsersByPermission(permissions, token);

            if (response.getStatusCode().is2xxSuccessful()) {
                if (response.getBody() != null) {
                    return response.getBody();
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
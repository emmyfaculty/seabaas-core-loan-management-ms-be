package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class RetrieveAllUsersByUserIdsService {

    private final FetchAllUsersByUserIdsClient fetchAllUsersByUserIdsClient;

    @Autowired
    public RetrieveAllUsersByUserIdsService(FetchAllUsersByUserIdsClient fetchAllUsersByUserIdsClient) {
        this.fetchAllUsersByUserIdsClient = fetchAllUsersByUserIdsClient;
    }

    public List<UserProfileDto> fetchAllUsersByUsersIds(String userIds, String token) {
        log.info("FetchAllUsersByUserIdsClient | fetchAllUsersByUsersIds | fetch all user with userId(s): {}", userIds);
        log.info("access token: {}", token);
        ResponseEntity<List<UserProfileDto>> response = fetchAllUsersByUserIdsClient.fetchAllUsersByUserIDs(userIds, token);
        try {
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
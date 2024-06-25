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
public class RetrieveAllUsersByUserIdsService {

    private final FetchAllUsersByUserIdsClient fetchAllUsersByUserIdsClient;

    @Autowired
    public RetrieveAllUsersByUserIdsService(FetchAllUsersByUserIdsClient fetchAllUsersByUserIdsClient) {
        this.fetchAllUsersByUserIdsClient = fetchAllUsersByUserIdsClient;
    }

    public List<UserProfileDto> fetchAllUsersByUsersIds(String userIds, String token) {
        log.info("FetchAllUsersByUserIdsClient | fetchAllUsersByUsersIds | fetch all user with userId(s): {}", userIds);
        token = prependBearerToAccessToken(token);
        log.info("access token: {}", token);
        ResponseEntity<UsersResponseDto> response = fetchAllUsersByUserIdsClient.fetchAllUsersByUserIDs(userIds, token, Constants.MODULE_NAME);
        try {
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
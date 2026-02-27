package co.peerless.seabaas.client.user;

import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.UnAuthorizedAccess;
import co.peerless.seabaas.util.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
public class RetrieveUserByDaoCodeService {

    private final GetUserByDaoCodeClient getUserByDaoCodeClient;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public RetrieveUserByDaoCodeService(GetUserByDaoCodeClient getUserByDaoCodeClient) {
        this.getUserByDaoCodeClient = getUserByDaoCodeClient;
    }

    public UserProfileDto getUserByDaoCode(String daoCode, String token) {
        token = "Bearer " + token;
        log.info("Fetching user by DAO code: {}", daoCode);

        try {
            ResponseEntity<UserByDaoCodeResponseDto> response = getUserByDaoCodeClient.getUserByDaoCode(
                    daoCode,
                    token,
                    Constants.MODULE_NAME
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                if (response.getBody() != null && response.getBody().isSuccess()) {
                    UserProfileDto userProfile = response.getBody().getData();

                    if (userProfile != null) {
                        // Set username if null or empty
                        if (userProfile.getUsername() == null || userProfile.getUsername().isEmpty()) {
                            userProfile.setUsername(
                                    userProfile.getEmail() != null ?
                                            userProfile.getEmail() :
                                            String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                        }

                        log.info("Successfully retrieved user by DAO code: {} - User: {} {}",
                                daoCode, userProfile.getFirstname(), userProfile.getLastname());
                        return userProfile;
                    } else {
                        throw new BadRequestException("User not found with DAO code: " + daoCode);
                    }
                } else {
                    throw new BadRequestException("User not found with DAO code: " + daoCode);
                }
            } else if (response.getStatusCode().is4xxClientError()) {
                throw new UnAuthorizedAccess("Invalid or expired token");
            } else {
                throw new InternalErrorException("Error occurred while fetching user by DAO code");
            }
        } catch (BadRequestException | UnAuthorizedAccess e) {
            throw e;
        } catch (Exception e) {
            log.error("Error fetching user by DAO code {}: {}", daoCode, e.getMessage(), e);
            throw new InternalErrorException("Error occurred while fetching user by DAO code: " + e.getMessage());
        }
    }
}

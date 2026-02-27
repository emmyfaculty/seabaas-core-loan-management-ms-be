package co.peerless.seabaas.client.user;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserByDaoCodeResponseDto {
    private boolean success;
    private UserProfileDto data;
}

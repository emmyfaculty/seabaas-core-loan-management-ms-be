package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class UsersResponseDto {

    private boolean success;
    @JsonProperty("data")
    List<UserProfileDto> users;
}

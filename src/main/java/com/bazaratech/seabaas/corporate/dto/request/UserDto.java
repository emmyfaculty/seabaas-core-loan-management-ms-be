package com.bazaratech.seabaas.corporate.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class UserDto {
    @NotNull(message = "UserId cannot be empty")
    private UUID id;
    private String firstname;
    private String lastname;
    @Setter(AccessLevel.NONE) // stops lombok from generating a getter method for this field
    private String email;
    @NotBlank(message = "Username cannot be empty")
    @Setter(AccessLevel.NONE) // stops lombok from generating a getter method for this field
    private String username;
    private String phone;
    private String image;
    private boolean is_active;
    private boolean verified;

    // if username is null or "" the use email as username
    public void setUsername(String username) {
        this.username = (username == null || username.isEmpty()) ? this.email : username;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}

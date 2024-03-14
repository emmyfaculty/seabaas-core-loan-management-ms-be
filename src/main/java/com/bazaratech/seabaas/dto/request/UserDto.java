package com.bazaratech.seabaas.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
    private String email;
    @NotBlank(message = "Username cannot be empty")
    private String username;
    private String phone;
    private String image;
    private boolean is_active;
    private boolean verified;
}

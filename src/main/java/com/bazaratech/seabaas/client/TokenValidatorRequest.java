package com.bazaratech.seabaas.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TokenValidatorRequest {
    @JsonProperty("token")
    private String token;
}

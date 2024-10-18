package com.bazaratech.seabaas.dto.response;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class UserAuthResponseDto {
    private String refresh;
    private String access;
}

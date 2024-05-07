package com.bazaratech.seabaas.corporate.dto.request;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class PermissionDto {
    private List<RoleDto> roles;
    private List<String> permissions;
    private List<String> modules;
    private boolean tenant_admin;
    private UserDto user;
}

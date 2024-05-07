package com.bazaratech.seabaas.corporate.dto.request;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class RoleDto {
        private String id;
        private List<PermissionDetailDto> permissions;
        private String createdAt;
        private String updatedAt;
        private String name;
        private String description;
        private boolean isActive;
        private boolean isLocked;
        private String tenant;
        private String createdBy;
}

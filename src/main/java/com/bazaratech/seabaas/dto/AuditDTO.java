package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AuditDTO {
    private Long auditID;
    private String action;
    private String sourceIP;
    private String roleId;
    private String fullName;
    private String userActivityType;
    private String microserviceName;
    private String endpointName;
    private String oldValuesJson;
    private String newValuesJson;
    private String affectedColumns;
    private String role;
    private String userName;
    private String userID;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime payloadCreatedDate;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime createdDate;
    private String ipAddress;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime startDate;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime endDate;
    private String branchCode;
    private String location;
    private String branchName;
    private String clientInfo;
    private String actionStatus;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime lastLogin;
    private String sessionID;
    private String module;
    private String moduleID;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime timestamp;

    // Getters and Setters
}

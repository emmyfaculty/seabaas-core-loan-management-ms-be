package com.bazaratech.seabaas.client.audit;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Data
public class AuditDto {
    private int auditID;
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
    //@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private String payloadCreatedDate;
    //@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private String createdDate;
    private String ipAddress;
    //@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private String startDate;
    //@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private String endDate;
    private String branchCode;
    private String location;
    private String branchName;
    private String clientInfo;
    private String actionStatus;
    //@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private String lastLogin;
    private String sessionID;
    private String module;
    private String moduleID;
    //@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private String timestamp;
    private String loanEntryInformation;
    private String loanProduct;
    private String loanAmount;
    private String debitAccountLedger;
    private String creditAccountLedger;

    private String customerId;
    private String customerAccountId;
}

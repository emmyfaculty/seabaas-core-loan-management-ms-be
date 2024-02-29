package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class LoanActivityDto {
    private UUID id;
    private String commentText;
    private String action;
    private Object createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private Object lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private Object approvedById;
    private LocalDateTime approvedDate;
    private String tenantId;
    private LocalDateTime deletedDate;
    private Object deletedById;
    private String deleteBy;
    private String loanId;
}

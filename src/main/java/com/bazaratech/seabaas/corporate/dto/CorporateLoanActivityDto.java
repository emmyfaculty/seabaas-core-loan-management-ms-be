package com.bazaratech.seabaas.corporate.dto;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.fasterxml.jackson.annotation.JsonBackReference;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

@Getter
@Setter
public class CorporateLoanActivityDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String commentText;
    private LoanActivityState action;
    private Object createdById;
    private String createdBy;
    private Timestamp dateCreated;
    private Object lastModifiedById;
    private String lastModifiedBy;
    private Timestamp lastModifiedDate;
    private String approvedBy;
    private Object approvedById;
    private Timestamp approvedDate;
    private String tenantId;
    private Timestamp deletedDate;
    private Object deletedById;
    private String deleteBy;

    @JsonBackReference
    private UUID loanId;
}


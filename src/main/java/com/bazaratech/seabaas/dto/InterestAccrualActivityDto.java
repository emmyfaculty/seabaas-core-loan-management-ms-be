package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonBackReference;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class InterestAccrualActivityDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private BigInteger interestAccrual;
    private Boolean isInterestAccrualRepaymentSuccessful;
    private String interestAccrualReferenceId;
    private String action;
    private String comment;
    private String createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String tenantId;
    private LocalDateTime deletedDate;
    private String deletedById;
    private String deleteBy;
    private String request;
    private String response;

    // Reference to LoanModel
    @JsonBackReference
    private UUID loanId;
}

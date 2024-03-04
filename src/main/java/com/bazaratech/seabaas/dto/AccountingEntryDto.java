package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonBackReference;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class AccountingEntryDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String accountEvent;
    private String debitLedger;
    private String creditLedger;
    private LocalDateTime deletedDate;
    private String deletedById;
    private String deleteBy;
    private String createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private LocalDateTime approvedDate;
    private String tenantId;

    // Reference to ProductModel
    @JsonBackReference
    private UUID productId;
}


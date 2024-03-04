package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class LoanDefaultersDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private int noOfDayDefaulted;
    private String createdDyId;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private LocalDateTime approvedDate;
    private BigInteger penaltyCharges;
    private String tenantId;
    private BigInteger defaultedInterestAmount;
    private BigInteger defaultedPrincipalAmount;

    // Reference to LoanModel
    private UUID loanId;

}


package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class LoanRepaymentActivityDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String comment;
    private String action;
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
    private BigInteger emi;
    private boolean isPrincipalRepaymentSuccessful;
    private BigInteger interest;
    private BigInteger outstandingPrincipalAtTheBeginning;
    private BigInteger outstandingPrincipalAtTheEnd;
    private BigInteger principalComponent;
    private boolean isPaymentCalculationCompleted;
    private String interestReferenceId;
    private boolean isInterestRepaymentSuccessful;
    private Boolean isPenaltyRepaymentSuccessful;
    private String penaltyReferenceId;
    private String principalReferenceId;
    private BigInteger penaltyAmountPaid;

    // Reference to LoanModel
    private UUID loanId;

}

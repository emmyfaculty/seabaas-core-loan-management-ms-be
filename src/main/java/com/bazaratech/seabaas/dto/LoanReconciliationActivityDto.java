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
public class LoanReconciliationActivityDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String comment;
    private String journalEntryResponseForPrincipal;
    private String journalEntryResponseForInterest;
    private String journalEntryResponseForPenalty;
    private String loanRepaymentJsonResponse;
    private boolean isPrincipalReconciled;
    private boolean isInterestReconciled;
    private boolean isPenaltyReconciled;
    private String createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String tenantId;
    private LocalDateTime deletedSate;
    private String deletedById;
    private String deleteBy;
    private BigInteger interestAmountSalculated;
    private BigInteger interestAmountCredited;
    private BigInteger interestAmountDebited;
    private BigInteger penaltyAmountCalculated;
    private BigInteger penaltyAmountCredited;
    private BigInteger penaltyAmountDebited;
    private BigInteger principalAmountCalculated;
    private BigInteger principalAmountCredited;
    private BigInteger principalAmountDebited;
    private BigInteger interestAccrualCalculated;
    private BigInteger interestAccrualCredited;
    private BigInteger interestAccrualDebited;
    private boolean isInterestAccrualReconciled;
    private String journalEntryResponseForInterestAccrual;

    // Reference to LoanModel
    private UUID loanId;

}

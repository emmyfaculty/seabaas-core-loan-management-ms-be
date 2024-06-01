package com.bazaratech.seabaas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.GenericGenerator;

import com.bazaratech.seabaas.enums.LiquidationEvent;
import com.bazaratech.seabaas.enums.LiquidationStatus;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "loan_liquidation")
@Setter
@Getter
public class LoanLiquidationModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "liquidation_event")
    private LiquidationEvent liquidationEvent;

    @Basic(optional = false)
    @Column(name = "loan_id")
    private UUID loanId;

    @Basic(optional = false)
    @Column(name = "loan_request_id")
    private UUID loanRequestId;

    @Column(name = "principal")
    private BigDecimal principal;

    @Column(name = "accrued_interest")
    private BigDecimal accruedInterest;

    @Column(name = "accrued_fee")
    private BigDecimal accruedFee;

    @Column(name = "accrued_penalty")
    private BigDecimal accruedPenalty;

    @Column(name = "total_paid_fees")
    private BigDecimal totalPaidFees;

    @Column(name = "total_paid_interest")
    private BigDecimal totalPaidInterest;

    @Column(name = "total_paid_principal")
    private BigDecimal totalPaidPrincipal;

    @Column(name = "total_paid_penalty")
    private BigDecimal totalPaidPenalty;

    @Column(name = "total_outstanding_loan_amount")
    private BigDecimal totalOutstandingLoanAmount;

    @Column(name = "outstanding_principal")
    private BigDecimal outstandingPrincipal;

    @Column(name = "prepayment_amount")
    private BigDecimal prepaymentAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "liquidation_status")
    private LiquidationStatus status;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "reviewed_by")
    private String reviewedBy;

    @Column(name = "reviewed_by_user_id")
    private UUID reviewedByUserId;

    @Column(name = "date_created")
    private LocalDateTime dateCreated;

    @Column(name = "date_reviewed")
    private LocalDateTime dateReviewed;

    @Column(name = "notify_customer")
    private Boolean notifyCustomer;

    @Column(name = "reason")
    private String reason;

}
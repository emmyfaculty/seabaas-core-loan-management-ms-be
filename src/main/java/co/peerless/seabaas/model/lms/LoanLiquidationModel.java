package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LiquidationStatus;
import co.peerless.seabaas.enums.PartialLiquidationAllocationType;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
@Entity
@Table(name = "lm_loan_liquidation")
@Setter
@Getter
public class LoanLiquidationModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_liquidation_event")
    private LiquidationEvent liquidationEvent;

    @Basic(optional = false)
    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Basic(optional = false)
    @Column(name = "lm_loan_request_id")
    private UUID loanRequestId;

    @Column(name = "lm_principal")
    private BigDecimal principal;

    @Column(name = "lm_accrued_interest")
    private BigDecimal accruedInterest;

    @Column(name = "lm_accrued_fee")
    private BigDecimal accruedFee;

    @Column(name = "lm_accrued_penalty")
    private BigDecimal accruedPenalty;

    @Column(name = "lm_total_paid_fees")
    private BigDecimal totalPaidFees;

    @Column(name = "lm_total_paid_interest")
    private BigDecimal totalPaidInterest;

    @Column(name = "lm_total_paid_principal")
    private BigDecimal totalPaidPrincipal;

    @Column(name = "lm_total_paid_penalty")
    private BigDecimal totalPaidPenalty;

    @Column(name = "lm_total_outstanding_loan_amount")
    private BigDecimal totalOutstandingLoanAmount;

    @Column(name = "lm_outstanding_principal")
    private BigDecimal outstandingPrincipal;

    @Column(name = "lm_prepayment_amount")
    private BigDecimal prepaymentAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_liquidation_status")
    private LiquidationStatus status;

    @Column(name = "lm_created_by")
    private String createdBy;

    @Column(name = "lm_created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "lm_reviewed_by")
    private String reviewedBy;

    @Column(name = "lm_reviewed_by_user_id")
    private UUID reviewedByUserId;

    @Column(name = "lm_date_created")
    private LocalDateTime dateCreated;

    @Column(name = "lm_date_reviewed")
    private LocalDateTime dateReviewed;

    @Column(name = "lm_notify_customer")
    private Boolean notifyCustomer;

    @Column(name = "lm_reason")
    private String reason;

    @Column(name = "lm_is_principal_repayment")
    private Boolean isPrincipalRepayment;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_liquidation_allocation")
    private PartialLiquidationAllocationType allocationType;

}

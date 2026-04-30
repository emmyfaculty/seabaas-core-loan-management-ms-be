package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.util.converters.LoanRepaymentStatusConverter;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "lm_loan_repayment_schedule")
@Getter
@Setter
public class LoanRepaymentScheduleModel implements Serializable {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = false)
    @Column(name = "lm_due_date")
    private LocalDate dueDate;

    @Basic(optional = true)
    @Column(name = "lm_schedule_start_date")
    private LocalDate scheduleStartDate;

    @Basic(optional = false)
    @Column(name = "lm_date_fully_paid")
    private LocalDate dateFullyPaid;

    @Basic(optional = true)
    @Column(name = "lm_grace_period")
    private LocalDate gracePeriod;

    @Basic(optional = false)
    @Column(name = "lm_total_amount")
    private BigDecimal totalAmount;

    @Basic(optional = false)
    @Column(name = "lm_principal")
    private BigDecimal principal;

    @Basic(optional = false)
    @Column(name = "lm_interest")
    private BigDecimal interest;

    @Column(name = "lm_fees")
    private BigDecimal fees;

    @Column(name = "lm_penalty")
    private BigDecimal penalty;

    @Column(name = "lm_penalty_on_interest")
    private BigDecimal penaltyOnInterest;

    @Column(name = "lm_penalty_on_principal")
    private BigDecimal penaltyOnPrincipal;

    @Column(name = "lm_total_amount_paid")
    private BigDecimal totalAmountPaid;

    @Column(name = "lm_principal_paid")
    private BigDecimal principalPaid;

    @Column(name = "lm_interest_accrued")
    private BigDecimal interestAccrued;

    @Column(name = "lm_fees_accrued")
    private BigDecimal feesAccrued;

    @Column(name = "lm_interest_paid")
    private BigDecimal interestPaid;

    @Column(name = "lm_fees_paid")
    private BigDecimal feesPaid;

    @Column(name = "lm_taxes")
    private BigDecimal taxes;

    @Column(name = "lm_taxes_paid")
    private BigDecimal taxesPaid;

    @Column(name = "lm_penalty_paid")
    private BigDecimal penaltyPaid;

    @Column(name = "lm_penalty_on_interest")
    private BigDecimal penaltyOnInterest;

    @Column(name = "lm_penalty_on_principal")
    private BigDecimal penaltyOnPrincipal;

    @Column(name = "lm_outstanding_principal_balance")
    private BigDecimal outstandingPrincipalBalance;

    @Column(name = "lm_opening_principal_balance")
    private BigDecimal openingPrincipalBalance;

    @Convert(converter = LoanRepaymentStatusConverter.class)
    @Basic(optional = false)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_payment_status")
    private LoanRepaymentStatus paymentStatus;



    @Convert(converter = LoanRepaymentStatusConverter.class)
    @Basic(optional = false)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_loan_status")
    private LoanRepaymentStatus loanStatus;


    @Column(name = "lm_deleted_date")
    private LocalDateTime deletedDate;

    @Lob
    @Column(name = "lm_deleted_by_id")
    private UUID deletedById;

    @Column(name = "lm_delete_by")
    private String deleteBy;

    @Basic(optional = false)
    @Lob
    @Column(name = "lm_created_by_id")
    private UUID createdById;

    @Basic(optional = false)
    @Column(name = "lm_created_by")
    private String createdBy;

    @Basic(optional = false)
    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;

    @Lob
    @Column(name = "lm_last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "lm_last_modified_by")
    private String lastModifiedBy;

    @Column(name = "lm_last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;

    //@Basic(optional = false)
    @Column(name = "lm_tenant_id")
    private String tenantId;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_is_deleted")
    private boolean isDeleted;

    @Column(name = "lm_lien_id")
    private UUID lienId;

    @Transient
    private String currency;

    @Column(name = "lm_periods_in_days")
    private int periodsInDay;

    @Column(name = "lm_deferred_interest")
    private BigDecimal deferredInterest;

    @Column(name = "lm_outstanding_penalty_balance")
    private BigDecimal outstandingPenaltyBalance;

    @Column(name = "lm_outstanding_interest_balance")
    private BigDecimal outstandingInterestBalance;

    @Column(name = "lm_total_outstanding_balance")
    private BigDecimal totalOutstandingBalance;
}


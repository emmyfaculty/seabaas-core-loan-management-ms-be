package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.TranchMethodEnum;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "lm_loan_disbursements")
@Setter
@Getter
public class LoanTranchModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @NotNull
    @Column(name = "lm_percentage")
    private BigDecimal percentage;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "lm_disburse_method")
    private DisbursementMethodEnum disburseMethod;

    @Column(name = "lm_applicable_tranch_method")
    @Enumerated(EnumType.STRING)
    private TranchMethodEnum applicableTranchMethod;

    @Column(name = "lm_tranch_frequency")
    @Enumerated(EnumType.STRING)
    private LoanRepaymentFrequency tranchFrequency;

    @Column(name = "lm_tranch_tenor_value")
    private Integer tranchTenorValue;

    @Column(name = "lm_tranch_tenor_period")
    @Enumerated(EnumType.STRING)
    private LoanTenorPeriod tranchTenorPeriod;

    @Column(name = "lm_custom_tranch_interval_value")
    private Integer customTranchIntervalValue;

    @Column(name = "lm_custom_tranch_interval_period")
    @Enumerated(EnumType.STRING)
    private LoanCustomTenorPeriod customTranchIntervalPeriod;

    @NotNull
    @Column(name = "lm_amount")
    private BigDecimal amount;

    @NotNull
    @Column(name = "lm_tranch_id")
    private Integer tranchId;

    @Column(name = "lm_scheduled_disbursement_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime scheduledDisbursementDate;

    @Column(name = "lm_disbursed_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime disbursedDate;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "lm_status")
    @NotNull
    private DisbursementStatusEnum disbursementStatus;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "lm_tranch_status")
    @NotNull
    private LoanStatus tranchStatus;

    @Basic(optional = false)
    @Lob
    @Column(name = "lm_created_by_id")
    @NotNull
    private UUID createdById;

    @Basic(optional = false)
    @Column(name = "lm_created_by")
    @NotNull
    private String createdBy;

    @Basic(optional = false)
    @Column(name = "lm_date_created")
    @NotNull
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;

    @Column(name = "lm_reviewed_by")
    private String reviewedBy;

    @Column(name = "lm_reviewer_comment")
    private String reviewerComment;

    @Column(name = "lm_reviewer_branch")
    private String reviewedBranch;

    @Lob
    @Column(name = "lm_reviewed_by_id")
    private UUID reviewedById;

    @Column(name = "lm_reviewed_date")
    private Timestamp reviewedDate;

    @Lob
    @Column(name = "lm_last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "lm_last_modified_by")
    private String lastModifiedBy;

    @Column(name = "lm_last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;

    @Column(name = "lm_deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;

    @Lob
    @Column(name = "lm_deleted_by_id")
    private UUID deletedById;

    @Column(name = "lm_delete_by")
    private String deleteBy;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_journal_request_body", columnDefinition = "jsonb")
    private String journal_request_body;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_journal_response_body", columnDefinition = "jsonb")
    private String journal_response_body;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_transaction_reversal_body", columnDefinition = "jsonb")
    private String transactionReversalBody;

    @Column(name = "lm_is_transaction_reversed")
    private boolean isTransactionReversed = false;

    @Column(name = "lm_is_disbursed")
    private boolean isDisbursed = false;

    @Column(name = "lm_request_id")
    @NotNull
    private UUID requestId;

    @Column(name = "lm_loan_id")
    private UUID loanId;


    @Column(name = "lm_allocated_charge_amount")
    private BigDecimal allocatedChargeAmount = BigDecimal.ZERO;

    @Column(name = "lm_allocated_tax_amount")
    private BigDecimal allocatedTaxAmount = BigDecimal.ZERO;

    @Column(name = "lm_total_deduction_amount")
    private BigDecimal totalDeductionAmount = BigDecimal.ZERO;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_charge_tax_allocation_body", columnDefinition = "jsonb")
    private String chargeTaxAllocationBody;
}



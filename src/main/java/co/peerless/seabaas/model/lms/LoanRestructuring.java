package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.RestructuringStatus;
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
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;
@Entity
@Table(name = "lm_loan_restructuring")
@Setter
@Getter
public class LoanRestructuring implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @NotNull
    @Column(name = "lm_customer_name")
    private String customerName;

    @NotNull
    @Column(name = "lm_customer_id")
    private String customerId;

    @NotNull
    @Column(name = "lm_acct_no")
    private String acctNo;

    @NotNull
    @Column(name = "lm_bvn")
    private String bvn;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @NotNull
    @Column(name = "lm_old_loan_id")
    private UUID oldLoanId;

    @NotNull
    @Column(name = "lm_loan_request_id")
    private UUID loanRequestId;

    @NotNull
    @Column(name = "lm_old_principal")
    private BigDecimal oldPrincipal;

    @Column(name = "lm_new_principal")
    private BigDecimal newPrincipal;

    @Column(name = "lm_total_outstanding_balance")
    private BigDecimal totalOutstandingBalance;

    @Column(name = "lm_total_penalty_accrued")
    private BigDecimal totalPenaltyAccrued;

    @Column(name = "lm_total_interest_accrued")
    private BigDecimal totalInterestAccrued;

    @Column(name = "lm_total_principal_owed")
    private BigDecimal totalPrincipalOwed;

    @Column(name = "lm_old_interest_rate")
    private BigDecimal oldInterestRate;

    @Column(name = "lm_new_interest_rate")
    private BigDecimal newInterestRate;

    @Column(name = "lm_loan_repayment_frequency")
    @Enumerated(EnumType.STRING)
    private LoanRepaymentFrequency repaymentFrequency;

    @Column(name = "lm_old_tenor_value")
    private Integer oldTenorValue;

    @Column(name = "lm_new_tenor_value")
    private Integer newTenorValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_old_tenor_period")
    private LoanTenorPeriod oldTenorPeriod;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_new_tenor_period")
    private LoanTenorPeriod newTenorPeriod;

    @Column
    @Enumerated(EnumType.STRING)
    private RestructuringStatus status;

    @Column(name = "lm_approved_date")
    private LocalDateTime approvalDate;

    @Column(name = "lm_created_by")
    private String createdBy;

    @Lob
    @Column(name = "lm_created_by_id")
    private UUID createdById;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Lob
    @Column(name = "lm_last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "lm_last_modified_by")
    private String lastModifiedBy;

    @Column(name = "lm_last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;

    @Column(name = "lm_reviewed_by")
    private String reviewedBy;

    @Lob
    @Column(name = "lm_reviewed_by_id")
    private UUID reviewedById;

    @Column(name = "lm_reviewed_date")
    private Timestamp reviewedDate;

    @Column(name = "lm_deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp deletedDate;

    @Lob
    @Column(name = "lm_deleted_by_id")
    private UUID deletedById;

    @Column(name = "lm_delete_by")
    private String deleteBy;

    @Column(name = "lm_initiator_branch")
    private String initiatorBranch;

    @Column(name = "lm_reviewer_branch")
    private String reviewerBranch;

    @Column(name = "lm_reviewer_comment")
    private String reviewerComment;


    @Column(name = "lm_generate_account")
    private Boolean generateAccount;

}


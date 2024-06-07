package com.bazaratech.seabaas.model;

import com.bazaratech.seabaas.enums.*;
import jakarta.persistence.*;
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
@Table(name = "loan_restructuring")
@Setter
@Getter
public class LoanRestructuring implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @NotNull
    @Basic(optional = false)
    @Column(name = "customer_name")
    private String customerName;

    @NotNull
    @Basic(optional = false)
    @Column(name = "customer_id")
    private String customerId;

    @NotNull
    @Basic(optional = false)
    @Column(name = "acct_no")
    private String acctNo;

    @NotNull
    @Basic(optional = false)
    @Column(name = "bvn")
    private String bvn;

    @Column(name = "loan_id")
    private UUID loanId;

    @NotNull
    @Column(name = "old_loan_id")
    private UUID oldLoanId;

    @NotNull
    @Column(name = "loan_request_id")
    private UUID loanRequestId;

    @NotNull
    @Column(name = "old_principal")
    private BigDecimal oldPrincipal;

    @Column(name = "new_principal")
    private BigDecimal newPrincipal;

    @Column(name = "total_outstanding_balance")
    private BigDecimal totalOutstandingBalance;

    @Column(name = "total_penalty_accrued")
    private BigDecimal totalPenaltyAccrued;

    @Column(name = "total_interest_accrued")
    private BigDecimal totalInterestAccrued;

    @Column(name = "total_principal_owed")
    private BigDecimal totalPrincipalOwed;

    @Column(name = "old_interest_rate")
    private BigDecimal oldInterestRate;

    @Column(name = "new_interest_rate")
    private BigDecimal newInterestRate;

    @Column(name = "old_tenor_value")
    private Integer oldTenorValue;

    @Column(name = "new_tenor_value")
    private Integer newTenorValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_tenor_period")
    private LoanTenorPeriod oldTenorPeriod;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_tenor_period")
    private LoanTenorPeriod newTenorPeriod;

    @Column
    @Enumerated(EnumType.STRING)
    private RestructuringStatus status;  //

    @Column(name = "approved_date")
    private LocalDateTime approvalDate;

    @Column(name = "created_by")
    private String createdBy;

    @Lob
    @Column(name = "created_by_id")
    private UUID createdById;

    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Lob
    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "last_modified_by")
    private String lastModifiedBy;

    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;

    @Column(name = "reviewed_by")
    private String reviewedBy;

    @Lob
    @Column(name = "reviewed_by_id")
    private UUID reviewedById;

    @Column(name = "reviewed_date")
    private Timestamp reviewedDate;

    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp deletedDate;

    @Lob
    @Column(name = "deleted_by_id")
    private UUID deletedById;

    @Column(name = "delete_by")
    private String deleteBy;

    @Column(name = "initiator_branch")
    private String initiatorBranch;

    @Column(name = "reviewer_branch")
    private String reviewerBranch;


    @Column(name = "reviewer_comment")
    private String reviewerComment;


}

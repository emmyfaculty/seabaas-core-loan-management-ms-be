package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.UUID;

import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.InterestAccrualOptionEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.enums.RepaymentAccountSourceEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.Setter;

import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Data
@Entity
@Table(name = "Loan")
@Setter
public class LoanModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID loanId;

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

    @NotNull
    @Column(name = "product_purpose")
    private String loanPurpose;

    @NotNull
    @Column(name = "principal")
    private BigDecimal principal;

    @NotNull
    @Column(name = "interest_rate")
    private Integer interestRate;

    @Column(name = "tenor_value")
    private Integer tenorValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenor_period")
    private LoanTenorPeriod tenorPeriod;

    @Column(name = "is_moratorium_req")
    private Boolean isMoratoriumReq;

    @Column(name = "moratorium_value")
    private Integer moratoriumValue;

    @Column(name = "moratorium_period")
    private String moratoriumPeriod;

    @Enumerated(EnumType.STRING)
    @Column(name = "moratorium_duration")
    private MoratoriumDuration moratoriumDuration;

    @Column(name = "is_grace_req")
    private Boolean isGraceReq;

    @Column(name = "grace_value")
    private Integer graceValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "grace_period")
    private LoanTenorPeriod gracePeriod;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "disburse_methd")
    private DisbursementMethodEnum disburseMethod;

    @Column(name = "disburse_acct")
    private String disburseAcct;

    @Column(name = "disburse_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp disburseDate;

    @Column(name = "other_acct_no")
    private String otherAcctNo;

    @Column(name = "is_disburse_not_req")
    private Boolean isDisburseNotReq;

    @Column(name = "notification_channel")
    private String notificationChannel;

    @Column(name = "repayment_channel")
    private String repaymentChannel;

    @Enumerated(EnumType.STRING)
    @Column(name = "repayment_source")
    private RepaymentAccountSourceEnum repaymentSource;

    @Column(name = "repayment_acct")
    private String repaymentAcct;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @NotNull
    private LoanStatus status;

    @Column(name = "tenant_id")
    private String tenantId;

    @Basic(optional = false)
    @Column(name = "created_by")
    private String createdBy;

    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private UUID createdById;

    @Basic(optional = false)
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

    @Column(name = "approved_by")
    private String approvedBy;

    @Lob
    @Column(name = "approved_by_id")
    private UUID approvedById;

    @Column(name = "approved_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp approvedDate;

    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp deletedDate;

    @Lob
    @Column(name = "deleted_by_id")
    private UUID deletedById;

    @Column(name = "delete_by")
    private String deleteBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_status")
    private RequestStatusEnum requestStatus;

    @Column(name = "equity_contribution_percent")
    private BigDecimal equityContributionPercent;

    @Column(name = "equity_contribution_amount")
    private BigDecimal equityContributionAmount;

    @Column(name = "is_equity_req")
    private boolean isEquityContributionRequired = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "repayment_frequency")
    private LoanRepaymentFrequency repaymentFrequency;

    @Column(name = "repayment_frequency_period")
    private String repaymentFrequencyPeriod;

    @Column(name = "repayment_frequency_start_date")
    private String repaymentFrequencyStartDate;

    @Column(name = "repayment_frequency_value")
    private String repaymentFrequencyValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "repayment_pattern")
    private LoanRepaymentPattern repaymentPattern;

    //@NotNull
    @Column(name = "disbursement_account_ledger_id")
    private String disbursementAccountLedgerId;

    @Basic(optional = false)
    @Column(name = "customer_category")
    private String customerCategory;

    @Column(name = "loan_account")
    private String loanAccount;

    @Column(name = "old_data")
    private String oldData;

    //@NotNull
    @Basic(optional = false)
    @Column(name = "is_notification_enabled")
    private boolean isNotificationEnabled;

    @Column(name = "supporting_document")
    private String supportingDocument;

    //@NotNull
    @Column(name = "currency")
    private String currency;

    @Column(name = "channel")
    private String channel;

    @Column(name = "draft_level")
    private int draftLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "application_stage")
    private LoanActivityState applicationStage;

    @Enumerated(EnumType.STRING)
    //@NotNull
    @Column(name = "disbursement_account_source")
    private DisbursementAccountSourceEnum disbursementAccountSource;

    @Enumerated(EnumType.STRING)
    //@NotNull
    @Column(name = "interest_accrual_option")
    private InterestAccrualOptionEnum interestAccrualOption;
    /*
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.MERGE, mappedBy = "loanId")
    private Collection<SystemEventsAuditModel> systemEventsAuditCollection;

     */
    /*
    @JoinColumn(name = "product_id", referencedColumnName = "id")
    @JsonBackReference
    @ManyToOne

     */
    //@NotNull
    @Column(name = "product_id")
    private UUID productId;

    //@NotNull
    @Column(name = "product_type")
    private UUID productType;

    @Column(name = "customer_branch")
    private String initiatorBranch;

    @Column(name = "approver_branch")
    private String approverBranch;

    @Column(name = "approver")
    private String approver;

    @Column(name = "approver_comment")
    private String approverComment;

    @Column(name = "product_name")
    private String productName;


    @Column(name = "is_draft")
    private boolean isLoanDraft;

    @Column(name = "is_request")
    private boolean isLoanRequest;

    @Column(name = "is_record")
    private boolean isLoanRecord;
    @Column(name = "relationship_officer")
    private String relationshipOfficer;

    @Column(name = "relationship_officer_name")
    private String relationshipOfficerName;

    @Column(name = "is_super_user")
    private boolean isSuperUser;

    @Column(name = "is_staff")
    private boolean isStaff;

    @Column(name = "picked")
    private String picked;

    @Column(name = "picked_date_time")
    private String pickedDateTime;

    @Column(name = "disbursed")
    private String disbursed;
    @Column(name = "retry_count")
    private Long retryCount;

    @Column(name = "next_retry_time")
    private Long nextRetryTime;





    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<DisburseLoanDetailsModel> disburseLoanDetailsCollection;

    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<InterestAccrualActivityModel> interestAccrualActivityCollection;

    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanRepaymentActivityModel> loanRepaymentActivityCollection;

/*
    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanActivityModel> loanActivityCollection;

 */

    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanReconciliationActivityModel> loanReconciliationActivityCollection;

    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL,mappedBy = "loanId")
    private Collection<LoanRepaymentScheduleModel> loanRepaymentScheduleCollection;

    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanAssetModel> loanAssetCollection;

    @JsonManagedReference
    @OneToOne(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private LoanDefaultersModel loanDefaulters;

}

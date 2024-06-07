package com.bazaratech.seabaas.model;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.InterestAccrualOptionEnum;
import com.bazaratech.seabaas.enums.InterestValueEffectiveDateEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanCustomTenorPeriod;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRequestType;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.enums.RepaymentAccountSourceEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.interfaces.LoanModelInterface;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.Basic;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToMany;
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
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Data
@Entity
@Table(name = "loan_management_request")
@Setter
@Getter
public class LoanRequestModel implements LoanModelInterface, Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID requestId;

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

    @Column(name = "turnover_earn_period")
    private String turnOverEarnPeriod;

    @Column(name = "turnover_earning_type")
    private String earningType;

    @Column(name = "turnover_duration")
    private Integer earningDuration;

    @Column(name = "earn_value")
    private BigDecimal earnValue;

    @NotNull
    @Column(name = "product_purpose")
    private String loanPurpose;

    @NotNull
    @Column(name = "principal")
    private BigDecimal principal;

    @Column(name = "disburse_amount")
    private BigDecimal disburseAmount;

    //@NotNull
    @Column(name = "interest_rate")
    private BigDecimal interestRate;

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

    @Column(name = "email")
    private String email;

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
    //@Temporal(TemporalType.TIMESTAMP)
    private Timestamp reviewedDate;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "loan_request_type")
    private LoanRequestType loanRequestType;

    @Column(name = "equity_contribution")
    private BigInteger equityContribution;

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

    @Column(name = "initiator_branch")
    private String initiatorBranch;

    @Column(name = "reviewer_branch")
    private String reviewerBranch;

    @Column(name = "reviewer")
    private String reviewer;

    @Column(name = "reviewer_comment")
    private String reviewerComment;

    @Column(name = "product_name")
    private String productName;


    @Column(name = "is_draft")
    private Boolean isLoanDraft;

    @Column(name = "is_request")
    private Boolean isLoanRequest;

    @Column(name = "is_record")
    private Boolean isLoanRecord;
    @Column(name = "relationship_officer")
    private String relationshipOfficer;

    @Column(name = "relationship_officer_name")
    private String relationshipOfficerName;

    @Column(name = "is_super_user")
    private Boolean superUser;

    @Column(name = "is_staff")
    private Boolean staff;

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

    @Column(name = "custom_start_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp customStartDate;
    @Column(name = "custom_tenor")
    private String customTenor;
    @Enumerated(value = EnumType.STRING)
    @Column(name = "custom_tenor_duration")
    private LoanCustomTenorPeriod customTenorDuration;

    @Column(name = "loan_type_name")
    private String loanTypeName;

    @Column(name = "loan_type_id")
    private UUID loanTypeId;

    @Column(name = "is_tranches_enabled")
    private boolean isTranchedDisbursementEnabled;

    @Column(name = "interest_value_effective_date")
    @Enumerated(value = EnumType.STRING)
    private InterestValueEffectiveDateEnum interestValueEffectiveDate;

    @Column(name = "interest_value_scheduled_date")
    private Timestamp interestValueScheduledDate;

    @Column(name = "changed_columns")
    private String changedColumns;

    @Column(name = "account_id")
    private String accountId;
    @Lob
    @Column(name = "tranches", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Collection<LoanDto.DisbursementTranche> tranches;
    @Column(name = "loan_id")
    private UUID loanId;
    @Column(name = "maturity_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp loanMaturityDate;
    @Column(name = "customer_branch")
    private String customerBranch;

/*
    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<DisburseLoanDetailsModel> disburseLoanDetailsCollection;

    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<InterestAccrualActivityModel> interestAccrualActivityCollection;

        @JsonManagedReference
        @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
        private Collection<LoanRepaymentActivityModel> loanRepaymentActivityCollection;

    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER,cascade= CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanActivityModel> loanActivityCollection;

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

   */
    @JsonManagedReference
    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL, mappedBy = "requestId")
    private Collection<LoanDisbursementModel> disbursements;
}


package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.dto.request.CustomRepaymentDateRange;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.MoratoriumTypeEnum;
import co.peerless.seabaas.enums.PerfomanceConfigurationEnum;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.TranchMethodEnum;
import co.peerless.seabaas.interfaces.LoanModelInterface;
import co.peerless.seabaas.util.converters.BulletTypeConverter;
import co.peerless.seabaas.util.converters.DisbursementAccountSourceConverter;
import co.peerless.seabaas.util.converters.DisbursementMethodConverter;
import co.peerless.seabaas.util.converters.InterestAccrualOptionConverter;
import co.peerless.seabaas.util.converters.InterestRateTypeConverter;
import co.peerless.seabaas.util.converters.InterestValueEffectiveDateConverter;
import co.peerless.seabaas.util.converters.LoanActivityStateConverter;
import co.peerless.seabaas.util.converters.LoanCustomTenorPeriodConverter;
import co.peerless.seabaas.util.converters.LoanRepaymentFrequencyConverter;
import co.peerless.seabaas.util.converters.LoanRepaymentPatternConverter;
import co.peerless.seabaas.util.converters.LoanRequestConverter;
import co.peerless.seabaas.util.converters.LoanStatusConverter;
import co.peerless.seabaas.util.converters.LoanTenorPeriodConverter;
import co.peerless.seabaas.util.converters.MoratoriumDurationConverter;
import co.peerless.seabaas.util.converters.MoratoriumTypeConverter;
import co.peerless.seabaas.util.converters.PerfomanceConfigurationConverter;
import co.peerless.seabaas.util.converters.RepaymentAccountSourceConverter;
import co.peerless.seabaas.util.converters.RequestStatusConverter;
import co.peerless.seabaas.util.converters.TranchMethodConverter;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "lm_loan")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanModel implements LoanModelInterface, Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID loanId;

    @NotNull
    @Column(name = "lm_customer_name")
    private String customerName;

    @NotNull
    @Column(name = "lm_customer_id")
    private String customerId;

    @Column(name = "lm_customer_number")
    private String customerNumber;

    @NotNull
    @Column(name = "lm_acct_no")
    private String acctNo;

    @NotNull
    @Column(name = "lm_bvn")
    private String bvn;

    // if value is set to 'true' then the fees will be fetched from locally-from DB.
    // otherwise default fees configured on product will apply
    @Column(name = "lm_is_apply_default_product_fees")
    private boolean isApplyDefaultProductFees;

    @Column(name = "lm_turnover_earn_period")
    private String turnOverEarnPeriod;

    @Column(name = "lm_turnover_earning_type")
    private String earningType;

    @Column(name = "lm_turnover_duration")
    private Integer earningDuration;

    @Column(name = "lm_earn_value")
    private BigDecimal earnValue;

    @NotNull
    @Column(name = "lm_product_purpose")
    private String loanPurpose;

    @NotNull
    @Column(name = "lm_principal")
    private BigDecimal principal;

    @Column(name = "lm_previous_principal")
    private BigDecimal previousPrincipal;

    @Column(name = "lm_principal_before_equity")
    private BigDecimal principalBeforeEquity;

    @Column(name = "lm_disburse_amount")
    private BigDecimal disburseAmount;

    //@NotNull
    @Column(name = "lm_interest_rate")
    private BigDecimal interestRate;

    @Column(name = "lm_tenor_value")
    private Integer tenorValue;

    @Convert(converter = LoanTenorPeriodConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_tenor_period")
    private LoanTenorPeriod tenorPeriod;

    @Column(name = "lm_is_moratorium_req")
    private Boolean isMoratoriumReq;

    @Column(name = "lm_moratorium_value")
    private Integer moratoriumValue;

    @Column(name = "lm_moratorium_period")
    private String moratoriumPeriod;

    @Convert(converter = MoratoriumTypeConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_moratorium_type")
    private MoratoriumTypeEnum moratoriumType;

    @Convert(converter = MoratoriumDurationConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_moratorium_duration")
    private MoratoriumDuration moratoriumDuration;

    @Column(name = "lm_is_grace_req")
    private Boolean isGraceReq;

    @Column(name = "lm_grace_value")
    private Integer graceValue;

    @Convert(converter = LoanTenorPeriodConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_grace_period")
    private LoanTenorPeriod gracePeriod;

    @Convert(converter = DisbursementMethodConverter.class)
    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "lm_disburse_method")
    private DisbursementMethodEnum disburseMethod;

    @Column(name = "lm_disburse_acct")
    private String disburseAcct;

    @Column(name = "lm_disburse_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp disburseDate;

    @Column(name = "lm_moratorium_expiry_date")
    private LocalDate moratoriumExpiryDate;

    @Column(name = "lm_other_acct_no")
    private String otherAcctNo;

    @Column(name = "lm_is_disburse_not_req")
    private Boolean isDisburseNotificationReq;

    @Column(name = "lm_notification_channel")
    private String notificationChannel;

    @Column(name = "lm_email")
    private String emails;

    @Column(name = "lm_repayment_channel")
    private String repaymentChannel;

    @Convert(converter = RepaymentAccountSourceConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_repayment_source")
    private RepaymentAccountSourceEnum repaymentSource;

    @Column(name = "lm_repayment_acct")
    private String repaymentAcct;

    @Convert(converter = LoanStatusConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_status")
    @NotNull
    private LoanStatus status;

    @Column(name = "lm_crms_code")
    private String crmsCode;

    @Column(name = "lm_tenant_id")
    private String tenantId;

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

    @Convert(converter = RequestStatusConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_request_status")
    private RequestStatusEnum requestStatus;

    @Convert(converter = LoanRequestConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_loan_request_type")
    private LoanRequestType loanRequestType;

    @Convert(converter = TranchMethodConverter.class)
    @Column(name = "lm_applicable_tranch_method")
    @Enumerated(EnumType.STRING)
    private TranchMethodEnum applicableTranchMethod;

    @Column(name = "lm_equity_contribution")
    private BigInteger equityContribution;

    @Column(name = "lm_is_equity_req")
    private boolean isEquityContributionRequired;

    @Convert(converter = LoanRepaymentFrequencyConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_repayment_frequency")
    private LoanRepaymentFrequency repaymentFrequency;

    @Convert(converter = LoanRepaymentPatternConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_repayment_pattern")
    private LoanRepaymentPattern repaymentPattern;

    @Column(name = "lm_repayment_start_date")
    private LocalDate repaymentStartDate;

    @Column(name = "lm_disbursement_account_ledger_id")
    private String disbursementAccountLedgerId;

    @Basic(optional = false)
    @Column(name = "lm_customer_category")
    private String customerCategory;

    @Column(name = "lm_loan_account")
    private String loanAccount;

    @Column(name = "lm_supporting_document")
    private String supportingDocument;

    @Column(name = "lm_currency")
    private String currency;

    @Column(name = "lm_channel")
    private String channel;

    @Convert(converter = LoanActivityStateConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_application_stage")
    private LoanActivityState applicationStage;

    @Convert(converter = DisbursementAccountSourceConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_disbursement_account_source")
    private DisbursementAccountSourceEnum disbursementAccountSource;

    @Convert(converter = InterestAccrualOptionConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_interest_accrual_option")
    private InterestAccrualOptionEnum interestAccrualOption;

    @Column(name = "lm_product_id")
    private UUID productId;

    @Column(name = "lm_product_type")
    private UUID productType;

    @Column(name = "lm_product_category_name")
    private String productCategoryName;

    @Column(name = "lm_product_type_name")
    private String productTypeName;

    @Column(name = "lm_initiator_branch")
    private String initiatorBranch;

    @Column(name = "lm_reviewer_branch")
    private String reviewerBranch;

    @Column(name = "lm_reviewer")
    private String reviewer;

    @Column(name = "lm_reviewer_comment")
    private String reviewerComment;

    @Column(name = "lm_booking_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp bookingDate;


    @Column(name = "lm_product_name")
    private String productName;


    @Column(name = "lm_is_draft")
    private Boolean isLoanDraft;

    @Column(name = "lm_is_request")
    private Boolean isLoanRequest;

    @Column(name = "lm_is_record")
    private Boolean isLoanRecord;
    @Column(name = "lm_relationship_officer")
    private String relationshipOfficer;

    @Column(name = "lm_relationship_officer_name")
    private String relationshipOfficerName;

    @Column(name = "lm_relationship_officer_email")
    private String relationshipOfficerEmail;

    @Column(name = "lm_relationship_officer_code")
    private String relationshipOfficerCode;

    @Column(name = "lm_is_super_user")
    private Boolean superUser;

    @Column(name = "lm_is_staff")
    private Boolean staff;

    @Column(name = "lm_disbursed")
    private String disbursed;

    @Column(name = "lm_custom_tenor")
    private Integer customTenor;

    @Convert(converter = LoanCustomTenorPeriodConverter.class)
    @Enumerated(value = EnumType.STRING)
    @Column(name = "lm_custom_tenor_duration")
    private LoanCustomTenorPeriod customTenorDuration;

    @Column(name = "lm_loan_type_name")
    private String loanTypeName;

    @Column(name = "lm_loan_type_id")
    private UUID loanTypeId;

    @Column(name = "lm_is_tranches_enabled")
    private boolean isTranchedDisbursementEnabled;

    @Column(name = "lm_is_credit_line")
    private boolean isCreditLine;

    @Column(name = "lm_is_loan_contract")
    private boolean isLoanContract;

    @Convert(converter = InterestValueEffectiveDateConverter.class)
    @Column(name = "lm_interest_value_effective_date")
    @Enumerated(value = EnumType.STRING)
    private InterestValueEffectiveDateEnum interestValueEffectiveDate;

    @Column(name = "lm_interest_value_scheduled_date")
    private Timestamp interestValueScheduledDate;

    @Column(name = "lm_changed_columns")
    private String changedColumns;

    @Column(name = "lm_account_id")
    private String accountId;

    @Column(name = "lm_maturity_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp loanMaturityDate;

    @Column(name = "lm_customer_branch")
    private String customerBranch;

    @Column(name = "lm_performance_category_id")
    private UUID performanceCategoryId;

    @Column(name = "lm_performance_category_name")
    private String performanceCategoryName;

    @Convert(converter = PerfomanceConfigurationConverter.class)
    @Column(name = "lm_performance_category_group")
    @Enumerated(value = EnumType.STRING)
    private PerfomanceConfigurationEnum performanceCategoryGroup;

    @Column(name = "lm_value_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp valueDate;

    @Column(name = "lm_insider_loan")
    private Boolean isInsiderLoan;

    @Column(name = "lm_investment_booking_id")
    private UUID cashInvestmentBookingId;

    @Column(name = "lm_last_eod_run")
    LocalDate lastEodDate;

    @Convert(converter = BulletTypeConverter.class)
    @Column(name = "lm_bullet_type")
    @Enumerated(value = EnumType.STRING)
    private BulletType bulletType;

    @Column(name = "lm_relationship_officer_branch")
    private String relationshipOfficerBranch;

    @Convert(converter = InterestRateTypeConverter.class)
    @Enumerated(value = EnumType.STRING)
    @Column(name = "lm_interest_rate_type")
    private InterestRateTypeEnum interestRateType;

    @Column(name = "lm_base_interest_rate")
    private BigDecimal baseInterestRate;

    @Column(name = "lm_interest_rate_spread")
    private BigDecimal interestRateSpread;

    @Column(name = "lm_is_placement")
    private boolean isPlacement;

    @Column(name = "lm_transaction_sub_source")
    private Integer transactionSubSource;

    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_credit_line_id")
    private UUID creditLineId;

    @Column(name = "lm_skip_customer_kyc_validation")
    private boolean skipCustomerKYCValidation;


    @Column(name = "lm_penal_interest")
    private BigDecimal penalInterest;

    @Column(name = "lm_originating_staff")
    private String loanOriginatingStaff;

    @Column(name = "lm_originating_branch")
    private String loanOriginatingBranch;

    @Column(name = "lm_is_slab")
    private Boolean isSlab = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_custom_date_range", columnDefinition = "jsonb")
    private List<CustomRepaymentDateRange> repaymentDateRange;

    @Column(name = "suspense_account")
    private String suspenseAccount;

    @Column(name = "is_suspense_account")
    private Boolean isSuspenseAccount;

    @Override
    public String getRepaymentFrequencyPeriod() {
        return null;
    }

    @Override
    public void setRepaymentFrequencyPeriod(String repaymentFrequencyPeriod) {

    }

    @Override
    public String getRepaymentFrequencyStartDate() {
        return null;
    }

    @Override
    public void setRepaymentFrequencyStartDate(String repaymentFrequencyStartDate) {

    }

    @Override
    public String getRepaymentFrequencyValue() {
        return null;
    }

    @Override
    public void setRepaymentFrequencyValue(String repaymentFrequencyValue) {

    }

}

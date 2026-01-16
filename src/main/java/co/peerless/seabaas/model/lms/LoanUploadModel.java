package co.peerless.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.UUID;


@Entity
@Table(name = "lm_loan_upload")
@Data
public class LoanUploadModel {

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_customer_id")
    private UUID customerId;

    @Column(name = "lm_acct_no")
    private String acctNo;

    @Column(name = "lm_product_purpose")
    private String productPurpose;

    @Column(name = "lm_principal")
    private Double principal;

    @Column(name = "lm_interest_rate")
    private Double interestRate;

    @Column(name = "lm_tenor_value")
    private Integer tenorValue;

    @Column(name = "lm_tenor_period")
    private String tenorPeriod;

    @Column(name = "lm_is_moratorium_req")
    private Boolean isMoratoriumReq;

    @Column(name = "lm_moratorium_value")
    private Integer moratoriumValue;

    @Column(name = "lm_moratorium_period")
    private String moratoriumPeriod;

    @Column(name = "lm_moratorium_duration")
    private String moratoriumDuration;

    @Column(name = "lm_disburse_method")
    private String disburseMethod;

    @Column(name = "lm_disburse_acct")
    private String disburseAcct;

    @Column(name = "lm_disburse_date")
    private String disburseDate;

    @Column(name = "lm_is_disburse_not_req")
    private Boolean isDisburseNotReq;

    @Column(name = "lm_repayment_source")
    private String repaymentSource;

    @Column(name = "lm_repayment_acct")
    private String repaymentAcct;

    @Column(name = "lm_equity_contribution")
    private Integer equityContribution;

    @Column(name = "lm_repayment_frequency")
    private String repaymentFrequency;

    @Column(name = "lm_repayment_pattern")
    private String repaymentPattern;

    @Column(name = "lm_disbursement_account_source")
    private String disbursementAccountSource;

    @Column(name = "lm_interest_accrual_option")
    private String interestAccrualOption;

    @Column(name = "lm_product_id")
    private UUID productId;

    @Column(name = "lm_relationship_officer")
    private UUID relationshipOfficer;

    @Column(name = "lm_relationship_officer_name")
    private String relationshipOfficerName;

    @Column(name = "lm_relationship_officer_email")
    private String relationshipOfficerEmail;

    @Column(name = "lm_custom_tenor")
    private Integer customTenor;

    @Column(name = "lm_custom_tenor_duration")
    private String customTenorDuration;

    @Column(name = "lm_interest_value_effective_date")
    private String interestValueEffectiveDate;

    @Column(name = "lm_interest_value_scheduled_date")
    private String interestValueScheduledDate;

    @Column(name = "lm_bullet_type")
    private String bulletType;

    @Column(name = "lm_repayment_start_date")
    private LocalDate repaymentStartDate;

    @Column(name = "lm_booking_date")
    private String bookingDate;

    @Column(name = "lm_end_date")
    private LocalDate endDate;

    @Column(name = "lm_paid_repayment_count")
    private Integer paidRepaymentCount;

    @Column(name = "lm_validation_status")
    private String validationStatus;

    @Column(name = "lm_failure_reason")
    private String failureReason;

    @Column(name = "lm_initial_interest_rate")
    private Double initialInterestRate;

    @Column(name = "lm_initial_interest_rate_duration")
    private Integer initialInterestRateDuration;

    @Column(name = "lm_loan_upload_type")
    private String loanUploadType;

    @Column(name = "lm_loan_type")
    private String loanType;

//    @Column(name = "lm_loan_account")
//    private String loanAccount;

    @Column(name = "lm_updated_at")
    private Timestamp updatedDate;
    @Column(name = "lm_created_at")
    private Timestamp createdDate;


}
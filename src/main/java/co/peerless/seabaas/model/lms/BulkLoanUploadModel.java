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

import java.sql.Timestamp;
import java.util.UUID;

/**
 * Entity for bulk loan upload records from CSV files.
 * Maps to the bulk_loan_upload table.
 */
@Entity
@Table(name = "bulk_loan_upload")
@Data
public class BulkLoanUploadModel {

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "account_number")
    private String accountNumber;

    @Column(name = "loan_product")
    private String loanProduct;

    @Column(name = "loan_purpose")
    private String loanPurpose;

    @Column(name = "principal_amount")
    private Double principalAmount;

    @Column(name = "interest_rate")
    private Double interestRate;

    @Column(name = "loan_tenor")
    private String loanTenor;

    @Column(name = "tenor_value")
    private Integer tenorValue;

    @Column(name = "tenor_period")
    private String tenorPeriod;

    @Column(name = "repayment_pattern")
    private String repaymentPattern;

    @Column(name = "repayment_frequency")
    private String repaymentFrequency;

    @Column(name = "disbursement_account")
    private String disbursementAccount;

    @Column(name = "repayment_account")
    private String repaymentAccount;

    @Column(name = "loan_type")
    private String loanType;

    @Column(name = "disburse_method")
    private String disburseMethod;

    @Column(name = "disbursement_account_source")
    private String disbursementAccountSource;

    @Column(name = "repayment_source")
    private String repaymentSource;

    @Column(name = "is_disburse_not_req")
    private Boolean isDisburseNotReq;

    @Column(name = "is_moratorium_req")
    private Boolean isMoratoriumReq;

    @Column(name = "equity_contribution")
    private Integer equityContribution;

    @Column(name = "interest_accrual_option")
    private String interestAccrualOption;

    @Column(name = "bullet_type")
    private String bulletType;

    @Column(name = "validation_status")
    private String validationStatus;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "created_at")
    private Timestamp createdAt;

    @Column(name = "updated_at")
    private Timestamp updatedAt;
}


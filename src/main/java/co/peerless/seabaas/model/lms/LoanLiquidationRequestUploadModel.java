package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LoanStatus;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

@Data
@Entity
@Table(name = "lm_bulk_loan_liquidation_request")
public class LoanLiquidationRequestUploadModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_batch_id", nullable = false)
    private String batchId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_loan_account")
    private String loanAccount;

    @Column(name = "lm_customer_id")
    private String customerId;

    @Column(name = "lm_customer_name")
    private String customerName;

    @Column(name = "lm_customer_number")
    private String customerNumber;

    @Column(name = "lm_loan_type")
    private String loanType;

    @Column(name = "lm_product_name")
    private String productName;

    @Column(name = "lm_total_outstanding_principal_amount")
    private BigDecimal totalOutstandingPrincipalAmount;

    @Column(name = "lm_total_outstanding_interest_amount")
    private BigDecimal totalOutstandingInterestAmount;

    @Column(name = "lm_total_outstanding_amount")
    private BigDecimal totalOutstandingAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_liquidation_type")
    private LiquidationEvent liquidationType;

    @Column(name = "lm_liquidation_amount")
    private BigDecimal liquidationAmount;

    @Column(name = "lm_liquidation_justification", length = 2000)
    private String liquidationJustification;

    @Column(name = "lm_currency")
    private String currency;

    @Column(name = "lm_notify_customer")
    private Boolean notifyCustomer;

    @Enumerated(EnumType.STRING)
    @Column(name = "lm_status")
    private LoanStatus status;

    @Column(name = "lm_status_description", length = 2000)
    private String statusDescription;

    @Column(name = "lm_is_deleted")
    private Boolean isDeleted = false;

    @Column(name = "lm_created_by")
    private String createdBy;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "lm_created_by_id")
    private UUID createdById;

    @Column(name = "lm_date_created")
    private Timestamp dateCreated;

    @Column(name = "lm_date_updated")
    private Timestamp dateUpdated;
}

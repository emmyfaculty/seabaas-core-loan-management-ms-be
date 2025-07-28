package co.peerless.seabaas.model.lms;


import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Setter
@Getter
@NoArgsConstructor
@Entity
@Table(name = "lm_charge_and_tax")
public class ChargeAndTaxModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_charge_type")
    private String chargeType;

    @Basic(optional = false)
    @Column(name = "lm_charge")
    private BigDecimal charge;

    @Column(name = "lm_unit")
    private String unit;

    @Column(name = "lm_apply")
    private String apply;

    @Basic(optional = false)
    @Column(name = "lm_initiate_charge_deduction")
    private boolean initiateChargeDeduction;

    @Column(name = "lm_charge_amount_type")
    private String chargeAmountType;

    @Basic(optional = false)
    @Column(name = "lm_initiate_charge_after")
    private int initiateChargeAfter;

    @Column(name = "lm_percent_charge")
    private String percentCharge;

    @Column(name = "lm_deduction_pattern")
    private String deductionPattern;

    @Column(name = "lm_period")
    private String period;

    @Basic(optional = false)
    @Column(name = "lm_period_num")
    private int periodNum;

    @Column(name = "lm_posting_frequency")
    private String postingFrequency;

    @Column(name = "lm_name")
    private String name;

    @Column(name = "lm_description")
    private String description;

    @Column(name = "lm_code")
    private String code;

    @Column(name = "lm_type")
    private String type;

    @Lob
    @Column(name = "lm_ledger")
    private String ledger;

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

    @Column(name = "lm_is_journal_posted")
    private boolean isJournalPosted = false;

    @Column(name = "lm_is_transaction_reversed")
    private boolean transactionReversed = false;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_transaction_response_body")
    private String transactionResponseBody;

    @Lob
    @Column(name = "lm_charge_tax_request_json", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String chargeTaxRequestJson;

    @Lob
    @Column(name = "lm_charge_tax_response_json", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String chargeTaxResponseJson;

    @Column(name = "lm_tenant_id")
    private String tenantId;

    @Column(name = "lm_deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;

    @Lob
    @Column(name = "lm_deleted_by_id")
    private UUID deletedById;

    @Column(name = "lm_delete_by")
    private String deleteBy;

    @JsonBackReference
    @JoinColumn(name = "disbursement_id", referencedColumnName = "lm_id")
    @ManyToOne
    private LoanTranchModel disbursementId;

    @Column(name = "lm_loan_id")
    private UUID loanId;
}

package com.bazaratech.seabaas.corporate.models;


import com.bazaratech.seabaas.model.LoanModel;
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
@Table(name = "corporate_charge_and_tax")
public class CorporateChargeAndTaxModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Column(name = "charge_type")
    private String chargeType;
    @Basic(optional = false)
    @Column(name = "charge")
    private Double charge;
    @Column(name = "unit")
    private String unit;
    @Column(name = "apply")
    private String apply;
    @Basic(optional = false)
    @Column(name = "initiate_charge_deduction")
    private boolean initiateChargeDeduction;
    @Column(name = "charge_amount_type")
    private String chargeAmountType;
    @Basic(optional = false)
    @Column(name = "initiate_charge_after")
    private int initiateChargeAfter;
    @Column(name = "percent_charge")
    private String percentCharge;
    @Column(name = "deduction_pattern")
    private String deductionPattern;
    @Column(name = "period")
    private String period;
    @Basic(optional = false)
    @Column(name = "period_num")
    private int periodNum;
    @Column(name = "posting_frequency")
    private String postingFrequency;
    @Column(name = "name")
    private String name;
    @Column(name = "description")
    private String description;
    @Column(name = "code")
    private String code;
    @Column(name = "type")
    private String type;
    @Lob
    @Column(name = "ledger")
    private String ledger;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private UUID createdById;
    @Basic(optional = false)
    @Column(name = "created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;
    @Lob
    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;
    @Column(name = "approved_by")
    private String approvedBy;
    @Column(name = "is_journal_posted")
    private boolean isJournalPosted = false;
    @Column(name = "is_transaction_reversed")
    private boolean transactionReversed = false;
    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "transaction_response_body")
    private String transactionResponseBody;
    @Lob
    @Column(name = "charge_tax_request_json", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String chargeTaxRequestJson;
    @Lob
    @Column(name = "charge_tax_response_json", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String chargeTaxResponseJson;
    @Lob
    @Column(name = "approved_by_id")
    private UUID approvedById;
    @Column(name = "approved_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime approvedDate;
    @Column(name = "tenant_id")
    private String tenantId;
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private UUID deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private CorporateLoanModel loanId;
}

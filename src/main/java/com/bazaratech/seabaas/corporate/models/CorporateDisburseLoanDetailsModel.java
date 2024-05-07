package com.bazaratech.seabaas.corporate.models;

import com.bazaratech.seabaas.model.LoanModel;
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
@Entity
@Table(name = "corporate_disburse_loan_details")
@Getter
@Setter
public class CorporateDisburseLoanDetailsModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "disbursement_method")
    private String disbursementMethod;
    @Column(name = "disburse_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime disburseDate;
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
    @Lob
    @Column(name = "approved_by_id")
    private UUID approvedById;
    @Column(name = "approved_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime approvedDate;
    @Basic(optional = false)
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
    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "journal_request_body", columnDefinition = "jsonb")
    private String journal_request_body;
    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "journal_response_body", columnDefinition = "jsonb")
    private String journal_response_body;
    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "transaction_reversal_body", columnDefinition = "jsonb")
    private String transactionReversalBody;
    @Column(name = "is_transaction_reversed")
    private boolean isTransactionReversed = false;
    @Column(name = "is_disbursement_success")
    private boolean isDisbursementSuccess = false;
    //@Lob
    //@Column(name = "disbursement_error")
   //private String disbursement_error;
    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private CorporateLoanModel loanId;
}

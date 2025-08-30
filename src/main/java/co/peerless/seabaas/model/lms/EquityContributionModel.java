package co.peerless.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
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
@Entity
@Table(name = "lm_equity_contribution")
@Getter
@Setter
public class EquityContributionModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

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

    @Column(name = "lm_deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;

    @Lob
    @Column(name = "lm_deleted_by_id")
    private UUID deletedById;

    @Column(name = "lm_delete_by")
    private String deleteBy;

    @Lob
    @Column(name = "lm_journal_request_body", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String journal_request_body;

    @Lob
    @Column(name = "lm_journal_response_body", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String journal_response_body;

    @Lob
    @Column(name = "lm_transaction_reversal_body", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String transactionReversalBody;

    @Column(name = "lm_is_transaction_reversed")
    private boolean isTransactionReversed = false;

    @Column(name = "lm_is_transaction_success")
    private boolean isTransactionSuccess = false;
    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_loan_id")
    private UUID loanId;
}



package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "equity_contribution")
@Getter
@Setter
public class EquityContributionModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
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
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private UUID deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @Lob
    @Column(name = "journal_request_body", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String journal_request_body;
    @Lob
    @Column(name = "journal_response_body", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String journal_response_body;
    @Lob
    @Column(name = "transaction_reversal_body", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String transactionReversalBody;
    @Column(name = "is_transaction_reversed")
    private boolean isTransactionReversed = false;
    @Column(name = "is_transaction_success")
    private boolean isTransactionSuccess = false;

    @JsonBackReference
    @JoinColumn(name = "request_id", referencedColumnName = "id")
    private UUID requestId;

    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    private UUID loanId;

}


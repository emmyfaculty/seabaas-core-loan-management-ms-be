package com.bazaratech.seabaas.model;

import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.DisbursementStatusEnum;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "loan_disbursements")
@Setter
@Getter
public class LoanDisbursementModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID disbursementId;

    @NotNull
    @Column(name = "percentage")
    private Integer percentage;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "disburse_methd")
    private DisbursementMethodEnum disburseMethod;

    @NotNull
    @Column(name = "amount")
    private BigDecimal amount;

    @NotNull
    @Column(name = "tranch_id")
    private Integer tranchId;

    @NotNull
    @Basic(optional = false)
    @Column(name = "scheduled_disbursement_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime scheduledDisbursementDate;

    @Column(name = "disbursed_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime disbursedDate;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "status")
    private DisbursementStatusEnum disbursementStatus;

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
    @Column(name = "is_disbursed")
    private boolean isDisbursed = false;
    @JsonBackReference
    @JoinColumn(name = "loan_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private LoanModel loanId;
}


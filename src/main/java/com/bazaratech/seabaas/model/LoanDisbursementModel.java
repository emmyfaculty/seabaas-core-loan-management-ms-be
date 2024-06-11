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
@Table(name = "lm_loan_disbursements")
@Setter
@Getter
public class LoanDisbursementModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID disbursementId;

    @NotNull
    @Column(name = "lm_percentage")
    private Integer percentage;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "lm_disburse_method")
    private DisbursementMethodEnum disburseMethod;

    @NotNull
    @Column(name = "lm_amount")
    private BigDecimal amount;

    @NotNull
    @Column(name = "lm_tranch_id")
    private Integer tranchId;

    @Column(name = "lm_scheduled_disbursement_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime scheduledDisbursementDate;

    @Column(name = "lm_disbursed_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime disbursedDate;

    @Enumerated(EnumType.STRING)
    @Basic(optional = false)
    @Column(name = "lm_status")
    private DisbursementStatusEnum disbursementStatus;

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

    @Column(name = "lm_deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;

    @Lob
    @Column(name = "lm_deleted_by_id")
    private UUID deletedById;

    @Column(name = "lm_delete_by")
    private String deleteBy;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_journal_request_body", columnDefinition = "jsonb")
    private String journal_request_body;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_journal_response_body", columnDefinition = "jsonb")
    private String journal_response_body;

    @Lob
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lm_transaction_reversal_body", columnDefinition = "jsonb")
    private String transactionReversalBody;

    @Column(name = "lm_is_transaction_reversed")
    private boolean isTransactionReversed = false;

    @Column(name = "lm_is_disbursed")
    private boolean isDisbursed = false;

    @Column(name = "lm_request_id")
    private UUID requestId;

    @Column(name = "lm_loan_id")
    private UUID loanId;
}



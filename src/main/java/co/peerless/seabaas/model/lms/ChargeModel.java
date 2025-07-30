package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.AccountEventEnum;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

@Table(name = "lm_charge")
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_charge_id", columnDefinition = "BINARY(16)")
    private UUID chargeId;

    @Column(name = "lm_name")
    @NotNull
    private String name;

    @Column(name = "lm_description")
    private String description;

    @Column(name = "lm_currency")
    @NotNull
    private String currency;

    @Column(name = "lm_currency_id")
    @NotNull
    private UUID currencyId;

    @Column(name = "lm_accounting_event")
    @Enumerated(EnumType.STRING)
    private AccountEventEnum accountingEvent;

    @Column(name = "lm_created_by")
    @NotNull
    private String createdBy;

    @Lob
    @Column(name = "lm_created_by_id")
    @NotNull
    private UUID createdById;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Lob
    @Column(name = "lm_last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "lm_last_modified_by")
    private String lastModifiedBy;

    @Column(name = "lm_last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;

    @Column(name = "lm_request_id")
    @NotNull
    private UUID loanRequestId;

    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Column(name = "lm_is_deleted")
    private boolean isDeleted;
}

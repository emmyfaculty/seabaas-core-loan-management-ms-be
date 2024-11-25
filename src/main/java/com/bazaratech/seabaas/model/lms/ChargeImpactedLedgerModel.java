package com.bazaratech.seabaas.model.lms;

import com.bazaratech.seabaas.enums.LedgerTypeEnum;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;
import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

@Table(name = "lm_charge_impacted_ledger")
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeImpactedLedgerModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_ledger_id")
    @NotNull
    private UUID ledgerId;

    @Column(name = "lm_ledger_name")
    @NotNull
    private String ledgerName;

    @Column(name = "lm_ledger_code")
    @NotNull
    private String ledgerCode;

    @Column(name = "lm_balance_impact")
    @NotNull
    private String balanceImpact;

    @Column(name = "lm_allocation")
    private Integer allocation;

    @Column(name = "lm_gl_class")
    @Lob
    @Enumerated(EnumType.STRING)
    private LedgerTypeEnum glClass;

    @Column(name = "lm_created_by")
    @NotNull
    private String createdBy;

    @Lob
    @Column(name = "lm_created_by_id")
    @NotNull
    private UUID createdById;

    @Column(name = "lm_date_created")
    @NotNull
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

    @Column(name = "lm_charge_id")
    @NotNull
    private UUID chargeId;

    @Column(name = "lm_is_deleted")
    private boolean isDeleted;
}

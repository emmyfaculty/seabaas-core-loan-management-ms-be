package com.bazaratech.seabaas.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

@Table(name = "lm_charge_value")
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargeValueModel implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_charge_value_id", columnDefinition = "BINARY(16)")
    private UUID chargeValueId;

    @Column(name = "lm_charge_type")
    @NotNull
    private String type;

    @Column(name = "lm_charge_type_array", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    @Lob
    private String chargeTypeArray;

    @Column(name = "lm_created_by")
    @NotNull
    private String createdBy;

    @Lob
    @Column(name = "lm_created_by_id")
    @NotNull
    private UUID createdById;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    @NotNull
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
}

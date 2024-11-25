package com.bazaratech.seabaas.model.lms;

import com.bazaratech.seabaas.enums.ChargeType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;
import java.io.Serializable;
import java.math.BigDecimal;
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
    private String charge_type;
    @Column(name = "lm_charge_amount")
    private BigDecimal charge_amount;
    @Column(name = "lm_charge_interval")
    private boolean charge_interval;
    @Column(name = "lm_charge_interval_value")
    private BigDecimal charge_interval_value;
    @Column(name = "lm_charge_amount_type")
    private ChargeType charge_amount_type;
    @Column(name = "lm_compare_charge_parameter")
    private String compare_charge_parameter;
    @Column(name = "lm_minimum_transaction_value")
    private BigDecimal minimum_transaction_value;
    @Column(name = "lm_maximum_transaction_value")
    private BigDecimal maximum_transaction_value;
    @Column(name = "lm_compare_charge_percentage_value")
    private BigDecimal compare_charge_percentage_value;
    @Column(name = "lm_compare_charge_currency_value")
    private BigDecimal compare_charge_currency_value;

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

    @Column(name = "lm_is_deleted")
    private boolean isDeleted;
}

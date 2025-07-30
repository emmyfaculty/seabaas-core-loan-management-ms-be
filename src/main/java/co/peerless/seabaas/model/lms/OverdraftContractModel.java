package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.OverdraftContractStatus;
import co.peerless.seabaas.enums.OverdraftRolloverSpecificationEnum;
import co.peerless.seabaas.util.converters.LoanTenorPeriodConverter;
import co.peerless.seabaas.util.converters.OverdraftContractStatusConverter;
import co.peerless.seabaas.util.converters.OverdraftRolloverSpecificationConverter;
import io.micrometer.common.lang.Nullable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_overdraft_contract")
@Getter
@Setter

public class OverdraftContractModel {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_product_id")
    private UUID productId;

    @Column(name = "lm_product_name")
    private String productName;

    @Column(name = "lm_customer_id")
    private UUID customerId;

    @Column(name = "lm_account_name")
    private String accountName;

    @Column(name = "lm_account_number")
    private String accountNumber;

    @Column(name = "lm_account_uuid")
    private UUID accountUUID;

    @Column(name = "lm_max_principal_limit")
    private BigDecimal maxPrincipalLimit;

    @Column(name = "lm_min_principal_limit")
    private BigDecimal minPrincipalLimit;

    @Column(name = "lm_total_principal")
    private BigDecimal totalPrincipal;

    @Column(name = "lm_interest_rate")
    private BigDecimal interestRate;

    @Column(name = "lm_penal_rate")
    private BigDecimal penalRate;

    @Convert(converter = OverdraftContractStatusConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_status")
    private OverdraftContractStatus status;

    @Column(name = "lm_currency")
    private String currency;

    @Convert(converter = LoanTenorPeriodConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_due_date_duration")
    private LoanTenorPeriod dueDateDuration;

    @Column(name = "lm_due_date_duration_value")
    private Integer dueDateDurationValue;

    @Nullable
    @Column(name = "lm_expiry_date", nullable = true)
    private LocalDate expiryDate;

    @Nullable
    @Column(name = "lm_tenor_date", nullable = true)
    private LocalDate tenorDate;

    @Nullable
    @Column(name = "lm_initiated_by_id")
    private UUID initiatedById;

    @Nullable
    @Column(name = "lm_initiated_by_name")
    private String initiatedByName;

    @Nullable
    @Column(name = "lm_approved_by_id")
    private UUID approvedById;

    @Nullable
    @Column(name = "lm_approved_by_name")
    private String approvedByName;

    @Convert(converter = OverdraftRolloverSpecificationConverter.class)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_overdraft_rollover_specification")
    private OverdraftRolloverSpecificationEnum overdraftRolloverSpecification;

    @Column(name = "lm_last_rollover_date")
    private LocalDateTime lastRolloverDate;

    @Column(name = "lm_last_rollover_reason")
    private String lastRolloverReason;

    @Column(name = "lm_last_capitalization_date")
    private LocalDate lastCapitalizationDate;

    @Column(name = "lm_crms")
    private String crms;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Column(name = "lm_date_updated")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateUpdated;
}

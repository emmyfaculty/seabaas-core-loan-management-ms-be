package com.bazaratech.seabaas.model.lms;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.enums.OverdraftRolloverSpecificationEnum;

import com.bazaratech.seabaas.util.converters.OverdraftContractStatusConverter;
import io.micrometer.common.lang.Nullable;
import jakarta.persistence.*;
import com.bazaratech.seabaas.util.converters.LoanTenorPeriodConverter;
import com.bazaratech.seabaas.util.converters.OverdraftRolloverSpecificationConverter;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.NamedStoredProcedureQueries;
import jakarta.persistence.NamedStoredProcedureQuery;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.StoredProcedureParameter;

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
    private LocalDateTime expiryDate;

    @Nullable
    @Column(name = "lm_tenor_date", nullable = true)
    private LocalDateTime tenorDate;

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

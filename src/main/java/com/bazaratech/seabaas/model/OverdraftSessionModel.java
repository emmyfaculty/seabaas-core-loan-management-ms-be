package com.bazaratech.seabaas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_overdraft_session")
@Getter
@Setter
public class OverdraftSessionModel {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_overdraft_id")
    private UUID overdraftId;

    @Column(name = "lm_principal")
    private BigDecimal principal;

    @Column(name = "lm_accrued_interest")
    private BigDecimal accruedInterest;

    @Column(name = "lm_taxes_and_charges")
    private BigDecimal taxesAndCharges;

    @Column(name = "lm_penalty")
    private BigDecimal penalty;

    @Column(name = "lm_principal_paid")
    private BigDecimal principalPaid;

    @Column(name = "lm_interest_paid")
    private BigDecimal interestPaid;

    @Column(name = "lm_taxes_and_charges_paid")
    private BigDecimal taxesAndChargesPaid;

    @Column(name = "lm_penalty_paid")
    private BigDecimal penaltyPaid;

    @Column(name = "lm_status")
    private String status;

    @Column(name = "lm_due_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dueDate;

    @Column(name = "lm_last_eod_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastEodDate;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Column(name = "lm_date_updated")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateUpdated;
}


package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;

@Entity
@Table(name = "overdraft_contract")
@Getter
@Setter
public class OverdraftContractModel {
    private static final long serialVersionUID = 1L;
    
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "account_name")
    private String accountName;

    @Column(name = "account_number")
    private String accountNumber;
    
    @Column(name = "account_uuid")
    private UUID accountUUID;

    @Column(name = "max_principal_limit")
    private Double maxPrincipalLimit;

    @Column(name = "min_principal_limit")
    private Double minPrincipalLimit;

    @Column(name = "total_principal")
    private Double totalPrincipal;

    @Column(name = "total_penalty")
    private Double totalPenalty;

    @Column(name = "total_accrued_interest")
    private Double totalAccruedInterest;

    @Column(name = "total_taxes_and_charges")
    private Double totalTaxesAndCharges;

    @Column(name = "total_principal_paid")
    private Double totalPrincipalPaid;

    @Column(name = "total_interest_paid")
    private Double totalInterestPaid;

    @Column(name = "total_taxes_and_charges_paid")
    private Double totalTaxesAndChargesPaid;

    @Column(name = "total_penalty_paid")
    private Double totalPenaltyPaid;

    @Column(name = "interest_rate")
    private Integer interestRate;

    @Column(name = "status")
    private String status;

    @Column(name = "currency")
    private String currency;

    @Column(name = "due_date_duration")
    private LoanTenorPeriod dueDateDuration;

    @Column(name = "due_date_duration_value")
    private Integer dueDateDurationValue;

    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Column(name = "date_updated")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateUpdated;

}

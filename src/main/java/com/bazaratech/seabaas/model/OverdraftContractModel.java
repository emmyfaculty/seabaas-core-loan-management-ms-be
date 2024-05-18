package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Table(name = "over_draft_contract")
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

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "account_number")
    private String accountNumber;
    
    @Column(name = "account_uuid")
    private UUID accountUUID;

    @Column(name = "max_principal_limit")
    private String maxPrincipalLimit;

    @Column(name = "min_principal_limit")
    private String minPrincipalLimit;

    @Column(name = "total_principal")
    private String totalPrincipal;

    @Column(name = "total_accrued_interest")
    private String totalAccruedInterest;

    @Column(name = "total_taxes_and_charges")
    private String totalTaxesAndCharges;

    @Column(name = "interest_rate")
    private String interestRate;

    @Column(name = "status")
    private String status;

    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

}

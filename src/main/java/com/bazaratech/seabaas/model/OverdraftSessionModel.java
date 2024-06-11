package com.bazaratech.seabaas.model;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.sql.Timestamp;
import java.util.UUID;

@Entity
@Table(name = "overdraft_session")
@Getter
@Setter
public class OverdraftSessionModel {
    private static final long serialVersionUID = 1L;
    
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "overdraft_id")
    private UUID overdraftId;

    @Column(name = "principal")
    private Double principal;

    @Column(name = "accrued_interest")
    private Double accruedInterest;

    @Column(name = "taxes_and_charges")
    private Double taxesAndCharges;

    @Column(name = "penalty")
    private Double penalty;

    @Column(name = "principal_paid")
    private Double principalPaid;

    @Column(name = "interest_paid")
    private Double interestPaid;

    @Column(name = "taxes_and_charges_paid")
    private Double taxesAndChargesPaid;

    @Column(name = "penalty_paid")
    private Double penaltyPaid;

    @Column(name = "status")
    private String status;

    @Column(name = "due_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dueDate;

    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;

    @Column(name = "date_updated")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateUpdated;

}

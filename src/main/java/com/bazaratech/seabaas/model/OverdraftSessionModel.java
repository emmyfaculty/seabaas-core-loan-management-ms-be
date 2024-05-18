package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Table(name = "over_draft_session")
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
    private UUID productId;

    @Column(name = "principal")
    private String principal;

    @Column(name = "accrued_interest")
    private String accruedInterest;

    @Column(name = "taxes_and_charges")
    private String taxesAndCharges;

    @Column(name = "status")
    private String status;

    @Column(name = "due_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dueDate;

    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;
}

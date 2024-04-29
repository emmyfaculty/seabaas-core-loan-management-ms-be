package com.bazaratech.seabaas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import org.checkerframework.checker.units.qual.C;
import org.hibernate.annotations.GenericGenerator;

import com.bazaratech.seabaas.enums.LiquidationEvent;
import com.bazaratech.seabaas.enums.LiquidationStatus;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "loan_liquidation")
@Setter
@Getter
public class LoanLiquidationModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "liquidation_event")
    private LiquidationEvent liquidationEvent;

    @Basic(optional = false)
    @Column(name = "loan_id")
    private UUID loanId;

    @Column(name = "principal")
    private double principal;

    @Column(name = "interest")
    private double interest;

    @Column(name = "fee")
    private double fee;

    @Column(name = "penalty")
    private double penalty;

    @Column(name = "total_paid_fees")
    private double totalPaidFees;

    @Column(name = "total_paid_interest")
    private double totalPaidInterest;

    @Column(name = "total_paid_principal")
    private double totalPaidPrincipal;

    @Column(name = "total_paid_penalty")
    private double totalPaidPenalty;

    @Enumerated(EnumType.STRING)
    @Column(name = "liquidation_status")
    private LiquidationStatus status;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "approved_by")
    private String approvedBy; 

    @Column(name = "approved_by_user_id")
    private UUID approvedByUserId;

    @Column(name = "date_created")
    private LocalDateTime dateCreated;

    @Column(name = "date_approved")
    private LocalDateTime dateApproved;

}
package com.bazaratech.seabaas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import org.checkerframework.checker.units.qual.C;
import org.hibernate.annotations.GenericGenerator;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.fasterxml.jackson.annotation.JsonSubTypes.Type;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
@Entity
@Table(name = "lm_eod_record")
@Setter
@Getter
public class EODRecordModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = false)
    @Column(name = "lm_loan_id")
    private UUID loanId;

    @Basic(optional = false)
    @Column(name = "lm_run_date")
    @Temporal(TemporalType.DATE)
    private LocalDate runDate;

    @Column(name = "lm_loan_type")
    private String status;

    @Column(name = "lm_interest_accural_status")
    private String interestAccuralStatus;

    @Column(name = "lm_performance_classification_status")
    private String performanceClassificationStatus;

    @Column(name = "lm_penalty_accural_status")
    private String penaltyAccuralStatus;

    @Column(name = "lm_principal_repayment_status")
    private String principalRepaymentStatus;

    @Column(name = "lm_interest_repayment_status")
    private String interestRepaymentStatus;

    @Column(name = "lm_penalty_repayment_status")
    private String penaltyRepaymentStatus;

    @Column(name = "lm_charges_repayment_status")
    private String chargesRepaymentStatus;

    @Column(name = "lm_message")
    private String message;

    @Lob
    @Column(name = "lm_data_dump", columnDefinition = "TEXT")
    private String dataDump;

    @Column(name = "lm_run_by")
    private String approvedBy;

    @Lob
    @Basic(optional = true)
    @Column(name = "lm_run_by_id")
    private UUID approvedById;

    @Basic(optional = false)
    @Column(name = "lm_created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime createdAt;
}


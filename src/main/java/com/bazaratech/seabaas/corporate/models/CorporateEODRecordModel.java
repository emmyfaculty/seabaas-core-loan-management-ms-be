package com.bazaratech.seabaas.corporate.models;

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

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "corporate_eod_record")
@Setter
@Getter

public class CorporateEODRecordModel implements Serializable {
    
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = false)
    @Column(name = "loan_id")
    private UUID loanId;

    @Basic(optional = false)
    @Column(name = "run_date")
    @Temporal(TemporalType.DATE)
    private LocalDate runDate;

    @Column(name = "status")
    private String status;

    @Column(name = "message")
    private String message;

    @Lob
    @Column(name = "data_dump", columnDefinition = "TEXT")
    private String dataDump;

    @Column(name = "run_by")
    private String approvedBy;

    @Lob
    @Basic(optional = true)
    @Column(name = "run_by_id")
    private UUID approvedById;

    @Basic(optional = false)
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime createdAt;

}

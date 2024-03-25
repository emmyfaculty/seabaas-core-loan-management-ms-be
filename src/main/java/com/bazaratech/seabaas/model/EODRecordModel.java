package com.bazaratech.seabaas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "eod_record")
@Setter
@Getter

public class EODRecordModel implements Serializable {
    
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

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

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "disbursement_method")
@Getter
@Setter
public class DisbursementMethodModel {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "uuid")
    private UUID id;

    @Column(name = "disbursement_name", nullable = false, unique = true, length = 20)
    private String disbursementName;

    @Column(name = "created_by", nullable = false, length = 200)
    private String createdBy;

    @Column(name = "is_disbursement_date_required")
    private int isDisbursementDateRequired;

    @Column(name = "date_created", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;

    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;

    @Column(name = "last_modified_by", length = 200)
    private String lastModifiedBy;

    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;
}

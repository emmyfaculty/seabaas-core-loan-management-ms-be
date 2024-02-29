package com.bazaratech.seabaas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "installment_frequency")
@Getter
@Setter
public class InstallmentFrequencyModel {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "uuid")
    private UUID id;

    @Column(name = "frequency_name", nullable = false, unique = true, length = 20)
    private String frequencyName;

    @Column(name = "created_by", nullable = false, length = 200)
    private String createdBy;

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

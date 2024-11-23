package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import com.bazaratech.seabaas.enums.PerfomanceConfigurationEnum;

import java.sql.Timestamp;
import java.util.UUID;

@Entity
@Table(name = "lm_performance_configuration")
@Getter
@Setter

public class PerformanceConfigurationModel {
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID lm_id;

    @Column(name = "lm_name")
    private String lm_name;

    @Column(name = "lm_description")
    private String lm_description;

    @Column(name = "lm_start_dpd")
    private int lm_startDpd;

    @Column(name = "lm_end_dpd")
    private int lm_endDpd;

    @Enumerated(value = EnumType.STRING)
    @Column(name = "lm_performance_classification")
    private PerfomanceConfigurationEnum lm_performanceClassification;

    @Column(name = "lm_date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lm_dateCreated;


    
}

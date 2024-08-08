package com.bazaratech.seabaas.model;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jdk.jfr.BooleanFlag;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "lm_floating_interest_details")
@Getter
@Setter
@NoArgsConstructor
public class FloatingInterestDetailsModel {
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_product_id")
    private UUID productId;

    @Column(name = "lm_product_name")
    private String productName;

    @Column(name = "lm_base_interest_rate")
    private BigDecimal baseInterestRate;

    @Column(name = "lm_offset_rate")
    private BigDecimal offsetRate;

    @Column(name = "lm_record_status")
    private Boolean isRecordProcessed;
    
}

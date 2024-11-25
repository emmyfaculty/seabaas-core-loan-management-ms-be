package com.bazaratech.seabaas.model.lms;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

@Entity
@Table(name = "lm_consumed_portfolio")
@Getter
@Setter
@NoArgsConstructor
public class ConsumedPortfolioModel implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Basic(optional = false)
    @Column(name = "lm_product_id")
    private UUID productId;

    @Basic(optional = false)
    @Column(name = "lm_consumed_value")
    private BigDecimal consumedValue;

    @Column(name = "lm_status")
    private String status;

    @Column(name = "lm_computation_date")
    private Timestamp dateComputed;
}

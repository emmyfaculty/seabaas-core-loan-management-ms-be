package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.util.Date;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "pricing_configuration")
@Getter
@Setter
public class PricingConfigurationModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "int_calc_method")
    private String intCalcMethod;
    @Column(name = "int_compute_days")
    private String intComputeDays;
    @Lob
    @Column(name = "int_rate_config_band")
    private Object intRateConfigBand;
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Date deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private Object deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @JoinColumn(name = "product_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private ProductModel productId;

}

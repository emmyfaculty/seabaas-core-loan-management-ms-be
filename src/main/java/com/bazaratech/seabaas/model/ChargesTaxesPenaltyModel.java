package com.bazaratech.seabaas.model;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serializable;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "charges_taxes_penalty")
@Getter
@Setter
public class ChargesTaxesPenaltyModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Lob
    @Column(name = "ChargeTaxEvent")
    private String chargeTaxEvent;
    @Basic(optional = false)
    @Column(name = "IsPenaltyReq")
    private boolean isPenaltyReq;
    @Column(name = "BreachPenalty")
    private String breachPenalty;
    @Column(name = "InterestRate")
    private Integer interestRate;
    @Column(name = "DeletedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date deletedDate;
    @Lob
    @Column(name = "DeletedById")
    private String deletedById;
    @Column(name = "DeleteBy")
    private String deleteBy;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "chargeTaxPenaltyId")
    private Collection<ChargeAndTaxModel> chargeAndTaxCollection;
    @JoinColumn(name = "ProductId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private ProductModel productId;
}

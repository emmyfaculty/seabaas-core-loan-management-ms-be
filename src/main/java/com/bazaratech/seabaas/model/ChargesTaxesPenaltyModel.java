package com.bazaratech.seabaas.model;

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.CascadeType;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Collection;
import java.util.Date;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "chargestaxespenalty")
@Getter
@Setter
public class ChargesTaxesPenaltyModel implements Serializable {

    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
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

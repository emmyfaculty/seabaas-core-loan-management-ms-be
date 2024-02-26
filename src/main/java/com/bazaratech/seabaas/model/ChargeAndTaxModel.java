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

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 *
 * @author sakawabob
 */
@Data
@Entity
@Table(name = "chargeandtax")
@Getter
@Setter
public class ChargeAndTaxModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
    @Column(name = "ChargeType")
    private String chargeType;
    @Basic(optional = false)
    @Column(name = "Charge")
    private int charge;
    @Column(name = "Unit")
    private String unit;
    @Column(name = "Apply")
    private String apply;
    @Basic(optional = false)
    @Column(name = "InitiateChargeDeduction")
    private boolean initiateChargeDeduction;
    @Column(name = "ChargeAmountType")
    private String chargeAmountType;
    @Basic(optional = false)
    @Column(name = "InitiateChargeAfter")
    private int initiateChargeAfter;
    @Column(name = "PercentCharge")
    private String percentCharge;
    @Column(name = "DeductionPattern")
    private String deductionPattern;
    @Column(name = "Period")
    private String period;
    @Basic(optional = false)
    @Column(name = "PeriodNum")
    private int periodNum;
    @Column(name = "PostingFrequency")
    private String postingFrequency;
    @Column(name = "Name")
    private String name;
    @Column(name = "Description")
    private String description;
    @Column(name = "Code")
    private String code;
    @Column(name = "Type")
    private String type;
    @Lob
    @Column(name = "Ledger")
    private String ledger;
    @Lob
    @Column(name = "ChargeTaxJson")
    private String chargeTaxJson;
    @Basic(optional = false)
    @Lob
    @Column(name = "CreatedById")
    private String createdById;
    @Basic(optional = false)
    @Column(name = "CreatedBy")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "DateCreated")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dateCreated;
    @Lob
    @Column(name = "LastModifiedById")
    private String lastModifiedById;
    @Column(name = "LastModifiedBy")
    private String lastModifiedBy;
    @Column(name = "LastModifiedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lastModifiedDate;
    @Column(name = "ApprovedBy")
    private String approvedBy;
    @Lob
    @Column(name = "ApprovedById")
    private String approvedById;
    @Column(name = "ApprovedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date approvedDate;
    @Column(name = "TenantId")
    private String tenantId;
    @Column(name = "DeletedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date deletedDate;
    @Lob
    @Column(name = "DeletedById")
    private String deletedById;
    @Column(name = "DeleteBy")
    private String deleteBy;
    @JoinColumn(name = "ChargeTaxPenaltyId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private ChargesTaxesPenaltyModel chargeTaxPenaltyId;
}

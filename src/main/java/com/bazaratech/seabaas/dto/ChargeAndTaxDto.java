package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonBackReference;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class ChargeAndTaxDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String chargeType;
    private int charge;
    private String unit;
    private String apply;
    private boolean initiateChargeDeduction;
    private String chargeAmountType;
    private int initiateChargeAfter;
    private String percentCharge;
    private String deductionPattern;
    private String period;
    private int periodNum;
    private String postingFrequency;
    private String name;
    private String description;
    private String code;
    private String type;
    private String ledger;
    private String chargeTaxJson;
    private String createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private LocalDateTime approvedDate;
    private String tenantId;
    private LocalDateTime deletedDate;
    private String deletedById;
    private String deleteBy;

    // Reference to ChargesTaxesPenaltyModel
    @JsonBackReference
    private UUID chargeTaxPenaltyId;

    // Other properties as needed...

    // Constructors, getters, setters, and other methods can be added here
}


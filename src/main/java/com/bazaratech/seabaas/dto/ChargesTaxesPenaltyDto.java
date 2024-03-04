package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;

@Getter
@Setter
public class ChargesTaxesPenaltyDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String chargeTaxEvent;
    private boolean isPenaltyReq;
    private String breachPenalty;
    private Integer interestRate;
    private LocalDateTime deletedDate;
    private String deletedById;
    private String deleteBy;

    // Reference to ProductModel
    private UUID productId;

    // Collection of ChargeAndTaxModel
    @JsonManagedReference
    private Collection<ChargeAndTaxDto> chargeAndTaxCollection;
}


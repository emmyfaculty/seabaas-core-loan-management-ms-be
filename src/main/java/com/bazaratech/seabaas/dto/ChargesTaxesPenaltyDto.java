package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.ChargeAndTaxApplicableType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargesTaxesPenaltyDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String event;
    private String chargeName;
    private double chargeValue;
    private ChargeAndTaxApplicableType applicableType;
    private String chargeType;
    private String currencyId;
    private String currency;
    private String chargeAndTaxId;
    private String tenantId;
    private String chargeId;
    private String eventId;
}


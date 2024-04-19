package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.ChargeAndTaxApplicableType;
import com.bazaratech.seabaas.enums.ChargeType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import java.io.Serializable;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargesTaxesPenaltyDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String event;
    private String chargeName;
    private int chargeValue;
    private ChargeAndTaxApplicableType applicableType;
    private ChargeType chargeType;
    private String currencyId;
    private String currency;
    private String chargeAndTaxId;
    private String tenantId;
    private String chargeId;
    private String eventId;
}


package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.ChargesTaxesPenaltyDto;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeAndTaxResponse {

    private UUID id;
    private String name;
    private String productId;
    private double interestRate;
    private int gracePeriodValue;
    private LoanTenorPeriod gracePeriodTenure;
    private String gracePeriodCalculation;
    @JsonProperty("chargesTaxesPenalties")
    private List<ChargesTaxesPenaltyDto> chargesTaxesPenalties;
}



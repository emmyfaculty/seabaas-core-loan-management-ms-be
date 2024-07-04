package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.ChargesTaxesPenaltyDto;
import com.bazaratech.seabaas.enums.GracePeriodCalculation;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.Collection;
import java.util.UUID;

@Getter
@Setter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductChargeAndTaxResponseBodyDto {

    private UUID id;
    private String name;
    private String productId;
    private Double interestRate;
    private int gracePeriodValue;
    private LoanTenorPeriod gracePeriodTenure;
    private GracePeriodCalculation gracePeriodCalculation;
    @JsonProperty("chargesTaxesPenalties")
    private Collection<ChargesTaxesPenaltyDto> chargesTaxesPenalties;
}



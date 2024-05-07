package com.bazaratech.seabaas.corporate.dto.response;

import com.bazaratech.seabaas.dto.ChargesTaxesPenaltyDto;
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
    @JsonProperty("chargesTaxesPenalties")
    private Collection<ChargesTaxesPenaltyDto> chargesTaxesPenalties;
}

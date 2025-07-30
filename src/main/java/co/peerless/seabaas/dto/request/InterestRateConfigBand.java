package com.bazaratech.seabaas.dto.request;


import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Getter
@Setter
public class InterestRateConfigBand {
    private UUID id;
    private BigDecimal minInterestRate;
    private BigDecimal maxInterestRate;
    private BigDecimal minPrincipalValue;
    private BigDecimal maxPrincipalValue;
    private UUID pricingConfigurationId;
}

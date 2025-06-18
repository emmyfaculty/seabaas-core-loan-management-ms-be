package com.bazaratech.seabaas.dto.request;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class PricingConfiguration {
    private UUID id;
    private String intCalcMethod;
    private String intComputeDays;
    private BigDecimal minIntRateConfigBand;
    private BigDecimal maxIntRateConfigBand;
    private String interestType;
    private UUID productId;
    private boolean isActive;
    private List<InterestRateConfigBand> intrestRateConfigBand;

    @Data
    @Getter
    @Setter
    public static class InterestRateConfigBand {
        private UUID id;
        private BigDecimal minInterestRate;
        private BigDecimal maxInterestRate;
        private BigDecimal minPrincipalValue;
        private BigDecimal maxPrincipalValue;
        private UUID pricingConfigurationId;
    }
}

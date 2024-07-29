package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class EffectiveLoanDetailsDto {
    private int tenorInRepaymentPeriodTerms;
    private BigDecimal periodRate;
    private BigDecimal dailyRate;
    private int totalTenorInDays;
}

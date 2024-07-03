package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EffectiveLoanDetailsDto {
    private int tenorInRepaymentPeriodTerms;
    private Double dailyRate;
}

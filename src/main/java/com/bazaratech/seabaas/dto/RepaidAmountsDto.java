package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

@Getter
@Setter
@ToString
public class RepaidAmountsDto {
    private BigDecimal repaidPenalty;
    private BigDecimal repaidInterest;
    private BigDecimal repaidPrincipal;
}

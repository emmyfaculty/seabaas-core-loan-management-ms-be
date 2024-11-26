package com.bazaratech.seabaas.dto.response;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class SingleLoanAccuralResponseDto {
    private BigDecimal accuredInterest;
    private int daysAccrued;
    private BigDecimal totalAccruedInterest;
    private String message;
}


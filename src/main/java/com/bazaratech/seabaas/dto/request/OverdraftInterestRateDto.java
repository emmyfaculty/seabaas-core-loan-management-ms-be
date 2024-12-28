package com.bazaratech.seabaas.dto.request;

import jakarta.validation.constraints.Null;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class OverdraftInterestRateDto {

    @Null
    private BigDecimal interestRate;
}

package com.bazaratech.seabaas.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Null;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class OverdraftInterestRateDto {

    @Null
    @DecimalMin(value = "0.0", inclusive = false, message = "interest rate must be greater than 0")
    private BigDecimal interestRate;
}

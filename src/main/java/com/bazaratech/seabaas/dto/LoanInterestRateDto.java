package com.bazaratech.seabaas.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoanInterestRateDto {
    private String loanAccount;
    private BigDecimal interestRate;

}

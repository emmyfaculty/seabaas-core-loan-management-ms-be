package com.bazaratech.seabaas.dto.request;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;



@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoanPenalInterestRateDto {
    private String loanAccount;
    private BigDecimal interestRate;
}

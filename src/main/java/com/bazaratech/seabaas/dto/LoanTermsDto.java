package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class LoanTermsDto {
    private Integer tenorValue;
    private LoanTenorPeriod tenorPeriod;
    private BigDecimal principal;
    private BigDecimal interestRate;
    private Boolean isAtLeastOneLoanTermModified;
    private LocalDate repaymentStartDate;
    private LoanRepaymentPattern repaymentPattern;
}

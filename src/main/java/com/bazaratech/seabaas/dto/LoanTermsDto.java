package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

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
}

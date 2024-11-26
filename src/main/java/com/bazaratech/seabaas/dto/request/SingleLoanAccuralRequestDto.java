package com.bazaratech.seabaas.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class SingleLoanAccuralRequestDto {
    private UUID loanId;
    private LocalDate runDate;
}


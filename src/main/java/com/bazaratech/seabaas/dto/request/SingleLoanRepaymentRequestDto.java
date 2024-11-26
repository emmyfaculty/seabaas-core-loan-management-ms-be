package com.bazaratech.seabaas.dto.request;

import java.time.LocalDate;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SingleLoanRepaymentRequestDto {
    private UUID loanId;
    private LocalDate repaymentDate;
}

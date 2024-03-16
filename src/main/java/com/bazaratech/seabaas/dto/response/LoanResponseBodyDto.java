package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.LoanDto;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class LoanResponseBodyDto {
    private UUID loanId;
    private String loanAccount;
    private LoanDto loan;
}

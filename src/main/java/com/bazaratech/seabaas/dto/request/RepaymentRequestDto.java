package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepaymentRequestDto {

    @NotNull(message = "Repayment Account cannot be null")
    private String repaymentAccount;

    @NotNull(message = "Amount to fund cannot be null")
    private BigDecimal amountFunded;

    @NotNull(message = "Debit Account cannot be null")
    private String debitAccount;

    @NotNull(message = "Loan Account cannot be null")
    private String loanAccount;

    private String loanId;
}

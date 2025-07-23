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

    @NotNull(message = "Request Id cannot be null")
    private String requestId;

    private String repaymentAccount;

    @NotNull(message = "Amount to fund cannot be null")
    private BigDecimal amountFunded;

    private String debitAccount;

    @NotNull(message = "Loan Account cannot be null")
    private String loanAccount;

    private String loanId;

    private String scheduleId;

}

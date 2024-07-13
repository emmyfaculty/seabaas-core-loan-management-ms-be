package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EODLogObjectDto {

    @JsonProperty("AccountNumber")
    private String accountNumber;

    @JsonProperty("CalculatedInterest")
    private BigDecimal calculatedInterest;

    @JsonProperty("AvailableBalance")
    private BigDecimal availableBalance;

    @JsonProperty("AmountToAccrue")
    private BigDecimal amountToAccrue;

    @JsonProperty("InterestAccuralLedgerCode")
    private String interestAccuralLedgerCode;

    @JsonProperty("ReasonForFailure")
    private String reasonForFailure;

    @JsonProperty("InterestIncomeLedgerCode")
    private String interestIncomeLedgerCode;

    @JsonProperty("PrincipalRepaymentLedgerCode")
    private String principalRepaymentLedgerCode;

    @JsonProperty("RepaymentAmount")
    private BigDecimal repaymentAmount;
}

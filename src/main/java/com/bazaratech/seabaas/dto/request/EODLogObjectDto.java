package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EODLogObjectDto {

    @JsonProperty("AccountNumber")
    private String accountNumber;

    @JsonProperty("CalculatedInterest")
    private double calculatedInterest;

    @JsonProperty("AvailableBalance")
    private double availableBalance;

    @JsonProperty("AmountToAccrue")
    private double amountToAccrue;

    @JsonProperty("InterestAccuralLedgerCode")
    private String interestAccuralLedgerCode;

    @JsonProperty("ReasonForFailure")
    private String reasonForFailure;

    @JsonProperty("InterestIncomeLedgerCode")
    private String interestIncomeLedgerCode;

    @JsonProperty("PrincipalRepaymentLedgerCode")
    private String principalRepaymentLedgerCode;

    @JsonProperty("RepaymentAmount")
    private double repaymentAmount;
}

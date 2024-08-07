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
public class EODAccuralLogObjectDto {

    @JsonProperty("LoanId")
    private String loanId;
    
    @JsonProperty("LoanAccountNumber")
    private String loanAccountNumber;

    @JsonProperty("CalculatedInterest")
    private BigDecimal calculatedInterest;

    @JsonProperty("AmountToAccrue")
    private BigDecimal amountToAccrue;

    @JsonProperty("InterestAccuralLedgerCode")
    private String interestAccuralLedgerCode;

    @JsonProperty("ReasonForFailure")
    private String reasonForFailure;

}

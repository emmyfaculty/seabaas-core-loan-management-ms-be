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
public class EODRepaymentLogObjectDto {

    @JsonProperty("LoanId")
    private String loanId;

    @JsonProperty("LoanAccountNumber")
    private String loanAccountNumber;

    @JsonProperty("RepaymentAccountBalance")
    private BigDecimal repaymentAccountBalance;

    @JsonProperty("RepaymentAccountNumber")
    private String repaymentAccountNumber;

    @JsonProperty("TotalRepaymentAmount")
    private BigDecimal totalRepaymentAmount;

    @JsonProperty("PrincipalRepaymentAmount")
    private BigDecimal principalRepaymentAmount;

    @JsonProperty("InterestRepaymentAmount")
    private BigDecimal interestRepaymentAmount;

    @JsonProperty("PenaltyRepaymentAmount")
    private BigDecimal penaltyRepaymentAmount;

    @JsonProperty("ReasonForFailure")
    private String reasonForFailure;

}

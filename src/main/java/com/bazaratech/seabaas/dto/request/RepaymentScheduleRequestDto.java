package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.UUID;

@Getter
@Setter
@ToString
public class RepaymentScheduleRequestDto {

    @NotNull(message = "InterestRate cannot be null")
    private BigDecimal interestRate;
    @NotNull(message = "Tenor value cannot be null")
    @Min(value = 1, message = "tenorValue canan")
    private Integer tenorValue;
    @NotNull(message = "Tenor period cannot be null")
    private LoanTenorPeriod tenorPeriod;
    @NotNull(message = "isMoratoriumReq cannot be null")
    private Boolean isMoratoriumReq;
    @NotNull(message = "moratorium value cannot be null")
    private Integer moratoriumValue;
    @NotNull(message = "moratorium period cannot be null")
    private String moratoriumPeriod;
    @NotNull(message = "Moratorium duration cannot be null")
    private MoratoriumDuration moratoriumDuration;
    @NotNull(message = "Repayment frequency cannot be null")
    private LoanRepaymentFrequency repaymentFrequency;
    @NotNull(message = "principal cannot be null")
    private BigDecimal principal;
    @NotNull(message = "equity contribution cannot be null")
    private BigInteger equityContribution;
    @NotNull(message = "repayment pattern cannot be null")
    private LoanRepaymentPattern repaymentPattern;
    @NotNull(message = "Grace period cannot be null")
    private LoanTenorPeriod gracePeriod;
    @NotNull(message = "isGraceReq cannot be null")
    private Boolean isGraceReq;
    private Integer graceValue;
    private UUID loanId;
}

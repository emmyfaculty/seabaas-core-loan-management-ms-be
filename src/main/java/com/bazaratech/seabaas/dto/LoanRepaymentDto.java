package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Setter
@Getter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanRepaymentDto {

    private BigDecimal totalPrinciple;
    private BigDecimal totalPrinciplePaid;
    private BigDecimal totalPrincipleBalance;
    private BigDecimal totalInterest;
    private BigDecimal totalInterestPaid;
    private BigDecimal totalInterestBalance;
    private BigDecimal totalPenalty;
    private BigDecimal pastDueObligationAmt;
    private BigDecimal totalOutstandingAmt;
    private BigDecimal totalPenaltyPaid;
    private BigDecimal totalPenaltyBalance;
    private LocalDate moratoriumExpiryDate;
    private BigDecimal OutstandingPrincipal;
    private Integer outstandingTenor;
    private String loanAccount;
    private LocalDateTime nextRepaymentDate;
    private boolean isMoratoriumPeriodActive;

}

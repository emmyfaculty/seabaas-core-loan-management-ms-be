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

    private Double totalPrinciple;
    private Double totalPrinciplePaid;
    private Double totalPrincipleBalance;
    private Double totalInterest;
    private Double totalInterestPaid;
    private Double totalInterestBalance;
    private Double totalPenalty;
    private Double pastDueObligationAmt;
    private Double totalOutstandingAmt;
    private Double totalPenaltyPaid;
    private Double totalPenaltyBalance;
    private LocalDate moratoriumExpiryDate;
    private BigDecimal OutstandingPrincipal;
    private Integer outstandingTenor;
    private String loanAccount;
    private LocalDateTime nextRepaymentDate;
    private boolean isMoratoriumPeriodActive;

}

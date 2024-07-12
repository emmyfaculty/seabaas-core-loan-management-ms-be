package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.Collection;
import java.math.BigDecimal;

import org.hibernate.mapping.List;
import org.springframework.cglib.core.Local;

import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.fasterxml.jackson.annotation.JsonProperty;

@Getter
@Setter
public class LoanRepaymentScheduleResponseDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private BigDecimal totalAccuredInterest;
    private BigDecimal totalFees;
    private BigDecimal totalPaidPrincipal;
    private BigDecimal totalPaidInterest;
    private BigDecimal totalPaidFees;
    private BigDecimal totalOutstandingPrincipal;
    private BigDecimal totalOutstandingInterest;
    private BigDecimal totalOutstandingLoanAmount;
    private BigDecimal totalOutstandingFees;
    private BigDecimal totalAccuredPenalty;
    private BigDecimal totalLoanRepaymentAmount;
    private int daysInArrears;
    private int daysInLatePayments;
    private BigDecimal pastDueObligationAmount;
    private String gracePeriod;
    
    @JsonProperty("schedule")
    private Collection<LoanRepaymentScheduleDto> schedule;



}


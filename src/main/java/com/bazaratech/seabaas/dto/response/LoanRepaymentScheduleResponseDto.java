package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.Collection;

import org.hibernate.mapping.List;
import org.springframework.cglib.core.Local;

import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.fasterxml.jackson.annotation.JsonProperty;

@Getter
@Setter
public class LoanRepaymentScheduleResponseDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private double totalAccuredInterest;
    private double totalFees;
    private double totalPaidPrincipal;
    private double totalPaidInterest;
    private double totalPaidFees;
    private double totalOutstandingPrincipal;
    private double totalOutstandingInterest;
    private double totalOutstandingLoanAmount;
    private double totalOutstandingFees;
    private double totalAccuredPenalty;
    private double totalLoanRepaymentAmount;
    private int daysInArrears;
    private int daysInLatePayments;
    private double pastDueObligationAmount;
    private String gracePeriod;
    
    @JsonProperty("schedule")
    private Collection<LoanRepaymentScheduleDto> schedule;



}


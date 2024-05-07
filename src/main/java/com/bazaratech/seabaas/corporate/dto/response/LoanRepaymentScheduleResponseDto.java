package com.bazaratech.seabaas.corporate.dto.response;

import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Collection;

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
    
    @JsonProperty("schedule")
    private Collection<LoanRepaymentScheduleDto> schedule;



}


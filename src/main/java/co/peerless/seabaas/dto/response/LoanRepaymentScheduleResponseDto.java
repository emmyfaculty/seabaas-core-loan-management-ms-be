package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Collection;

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


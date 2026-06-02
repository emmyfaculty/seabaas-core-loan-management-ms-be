package co.peerless.seabaas.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class PartialLiquidationResult {

    private RepaidAmountsDto repaidAmounts;
    private BigDecimal remainingOutstandingBalance;
    private String responseMessage;
    private List<LoanRepaymentScheduleDto> repaymentSchedule;
}

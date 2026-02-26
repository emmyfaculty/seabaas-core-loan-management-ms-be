package co.peerless.seabaas.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class PartialLiquidationResult {

    private RepaidAmountsDto repaidAmounts;
    private BigDecimal remainingOutstandingBalance;
    private String responseMessage;
}
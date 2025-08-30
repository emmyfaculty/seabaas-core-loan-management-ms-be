package co.peerless.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class SingleLoanAccuralResponseDto {
    private BigDecimal accuredInterest;
    private int daysAccrued;
    private BigDecimal totalAccruedInterest;
    private String message;
}


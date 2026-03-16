package co.peerless.seabaas.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoanInterestRateDtoV2 {
    private String loanAccount;
    private BigDecimal interestRate;
    private boolean isValid;
    private String message;
    private String reason;
}

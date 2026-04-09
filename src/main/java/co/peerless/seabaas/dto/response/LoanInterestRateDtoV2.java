package co.peerless.seabaas.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class LoanInterestRateDtoV2 {
    private String loanAccount;
    private BigDecimal interestRate;
    private BigDecimal newInterestRate;
    private boolean isValid;
    private String message;
    private String reason;
}

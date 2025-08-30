package co.peerless.seabaas.services.model;


import co.peerless.seabaas.enums.EODStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RepaymentProcessingResult {

    private BigDecimal totalRepaymentAmount;
    private BigDecimal principalRepaymentAmount;
    private BigDecimal interestRepaymentAmount;
    private BigDecimal penaltyRepaymentAmount;
    private BigDecimal repaymentAccountBalance;
    private EODStatusEnum status;
    private boolean isFullPayment;
    private String message;

    public void appendMessage(String newMessage) {
        if(this.message == null) {
            this.message = "";
        }
        this.message = String.join( "\n", this.message, newMessage);
    }
}

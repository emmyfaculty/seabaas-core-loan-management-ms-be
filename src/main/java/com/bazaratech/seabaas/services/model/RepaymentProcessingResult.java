package com.bazaratech.seabaas.services.model;


import com.bazaratech.seabaas.enums.EODStatusEnum;
import lombok.*;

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

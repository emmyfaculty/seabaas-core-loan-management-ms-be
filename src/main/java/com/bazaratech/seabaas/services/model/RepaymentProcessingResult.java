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
    private String message;

    public void appendMessage(String newMessage) {

        this.message = String.join(this.message, "\n", newMessage);
    }
}

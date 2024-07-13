package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
    @Getter
    public class InnerOverDraftResponseDto {
        private String overdraftProduct;
        private String status;
        private String accountNumber;
        private BigDecimal overdraftLimit;
        private BigDecimal amountOverdrown;
        private BigDecimal interest;
        private BigDecimal totalRepayment;
        private BigDecimal amountPaid;
        private BigDecimal outstandingBalance;
        private BigDecimal principalBalance;
        private BigDecimal interestBalance;
        private Long daysLate;
        private BigDecimal penaltyDue;
        private String currency;
    }
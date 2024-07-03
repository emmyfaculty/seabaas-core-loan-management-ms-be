package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

    @Setter
    @Getter
    public class InnerOverDraftResponseDto {
        private String overdraftProduct;
        private String status;
        private String accountNumber;
        private Double overdraftLimit;
        private Double amountOverdrown;
        private Integer interest;
        private Double totalRepayment;
        private Double amountPaid;
        private Double outstandingBalance;
        private Double principalBalance;
        private Double interestBalance;
        private Long daysLate;
        private Double penaltyDue;
        private String currency;
    }
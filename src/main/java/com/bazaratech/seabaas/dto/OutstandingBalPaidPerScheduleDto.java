package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class OutstandingBalPaidPerScheduleDto {
    private UUID scheduleId;
    private BigDecimal totalAmountPaid;
    private BigDecimal InterestPaid;
    private BigDecimal principalPaid;
    private LoanRepaymentStatus paymentStatus = LoanRepaymentStatus.PAID;
}

package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class OutstandingBalPaidPerScheduleDto {
    private UUID scheduleId;
    private Double totalAmountPaid;
    private Double InterestPaid;
    private Double principalPaid;
    private LoanRepaymentStatus paymentStatus = LoanRepaymentStatus.PAID;
}

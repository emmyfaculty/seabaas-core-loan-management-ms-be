package com.bazaratech.seabaas.services.model;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bazaratech.seabaas.model.lms.OverdraftContractModel;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OverdraftAccrualTransactionProcessingResult {

    private BigDecimal interestAccrued;
    private int noOfDaysAccrued;
    private List<LocalDate> daysAccruedFor;
    private AccrualTransactionProcessingResult transactionProcessingResult;
    private boolean eodAlreadyRun;
    private String message;
}

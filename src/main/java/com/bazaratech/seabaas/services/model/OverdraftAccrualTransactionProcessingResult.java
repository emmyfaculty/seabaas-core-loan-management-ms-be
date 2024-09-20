package com.bazaratech.seabaas.services.model;

import com.bazaratech.seabaas.model.OverdraftContractModel;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OverdraftAccrualTransactionProcessingResult {

    private BigDecimal interestAccrued;
    private int noOfDaysAccrued;
    private AccrualTransactionProcessingResult transactionProcessingResult;
    private boolean eodAlreadyRun;
}

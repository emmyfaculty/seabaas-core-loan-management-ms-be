package co.peerless.seabaas.services.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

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

package co.peerless.seabaas.dto.request;


import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomRepaymentSummaryRequest {
    private LocalDate repaymentStartDate;
    private LocalDate loanEffectiveDate;
    private int loanTenorValue;
    private LoanTenorPeriod loanTenorPeriod;
    private LoanCustomTenorPeriod repaymentFrequency;
    private Integer interval;
}

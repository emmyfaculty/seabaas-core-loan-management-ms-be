package co.peerless.seabaas.dto.response;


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
public class CustomRepaymentSummaryResponse {
    private LocalDate loanEffectiveDate;
    private LocalDate loanEffectiveEndDate;
    private Integer shortenLoanTenorValue;
    private LoanTenorPeriod shortenLoanTenorPeriod;
    private Integer extendedLoanTenorValue;
    private LoanTenorPeriod extendedLoanTenorPeriod;
    private Integer shortenPeriod;
    private Integer extendedPeriod;
    private LocalDate shortenAnniversaryDay;
    private LocalDate extendedAnniversaryDay;
}

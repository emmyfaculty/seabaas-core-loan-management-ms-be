package co.peerless.seabaas.dto.request;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SingleLoanRepaymentRequestDto {
    private UUID loanId;
    private LocalDate repaymentDate;
}

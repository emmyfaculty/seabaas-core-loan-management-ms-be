package co.peerless.seabaas.dto.request;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Setter
@Getter
public class SingleLoanAccuralRequestDto {
    private UUID loanId;
    private LocalDate runDate;
}


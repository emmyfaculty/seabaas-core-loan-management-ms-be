package co.peerless.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class LoanRateValidationResult {
    private boolean valid;
    private String message;
    private String reason;
}

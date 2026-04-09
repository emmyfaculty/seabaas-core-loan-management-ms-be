package co.peerless.seabaas.dto.request;


import co.peerless.seabaas.util.annotations.TwoDecimalPlaces;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.validator.constraints.Length;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class LoanInterestRequestUpdateDto {
    @NotEmpty(message = "loanAccount is mandatory")
    @Length(min = 12, max = 12, message = "loanAccount must be 10 digit long")
    @Schema(name = "loanAccount", example = "LM3093622258", requiredMode = Schema.RequiredMode.AUTO)
    private String loanAccount;

    @NotNull(message = "interestRate is mandatory")
    @DecimalMin(value = "0.00", inclusive = false, message = "invalid interestRate")
    @TwoDecimalPlaces(message = "interestRate must have exactly 2 decimal places")
    @Schema(name = "interestRate", example = "50.00", requiredMode = Schema.RequiredMode.AUTO)
    private BigDecimal interestRate;

    @NotNull(message = "newInterestRate is mandatory")
    @DecimalMin(value = "0.00", inclusive = false, message = "invalid newInterestRate")
    @TwoDecimalPlaces(message = "newInterestRate must have exactly 2 decimal places")
    @Schema(name = "newInterestRate", example = "50.00", requiredMode = Schema.RequiredMode.AUTO)
    private BigDecimal newInterestRate;
}

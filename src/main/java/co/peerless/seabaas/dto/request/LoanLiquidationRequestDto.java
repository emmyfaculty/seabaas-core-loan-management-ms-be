package co.peerless.seabaas.dto.request;


import co.peerless.seabaas.enums.PartialLiquidationAllocationType;
import co.peerless.seabaas.util.BigDecimalDeserializer;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanLiquidationRequestDto {
    @NotNull(message = "prepayment amount cannot be null")
    @DecimalMin(value = "1.00", message = "The amount must be at least 1.00")
    @JsonDeserialize(using = BigDecimalDeserializer.class)
    private BigDecimal prepaymentAmount;
    @NotNull(message = "LoanId cannot be null")
    private UUID loanId;
    @NotBlank(message = "Reason cannot be null or empty")
    private String reason;
    private Boolean isPrincipalRepayment = false;
    private boolean shouldNotifyCustomer;
    private Boolean isOverdraw = false;
    @NotBlank(message = "Partial Liquidation allocation cannot be null or empty")
    private PartialLiquidationAllocationType allocationType = PartialLiquidationAllocationType.DEFAULT_ORDERED;
    
}

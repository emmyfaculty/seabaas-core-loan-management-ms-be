package com.bazaratech.seabaas.dto.request;



import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class LoanLiquidationRequestDto {
    @NotNull(message = "prepayment amount cannot be null")
    @DecimalMin(value = "1.00", message = "The amount must be at least 1.00")
    private BigDecimal prepaymentAmount;
    @NotNull(message = "LoanId cannot be null")
    private UUID loanId;
    @NotBlank(message = "Reason cannot be null or empty")
    private String reason;
    private boolean shouldNotifyCustomer;
    
}

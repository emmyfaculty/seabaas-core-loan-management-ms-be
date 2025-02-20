package com.bazaratech.seabaas.dto.request;



import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

import com.bazaratech.seabaas.util.BigDecimalDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

@Getter
@Setter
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
    
}

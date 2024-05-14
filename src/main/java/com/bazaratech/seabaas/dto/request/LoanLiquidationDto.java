package com.bazaratech.seabaas.dto.request;



import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class LoanLiquidationDto {
    @NotNull(message = "LoanId cannot be null")
    private UUID loanId;
    @NotBlank(message = "Reason cannot be null or empty")
    private String reason;
    private boolean shouldNotifyCustomer;
    
}

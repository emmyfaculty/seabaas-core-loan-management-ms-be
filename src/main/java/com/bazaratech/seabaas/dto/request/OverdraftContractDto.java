package com.bazaratech.seabaas.dto.request;
import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.cglib.core.Local;
import java.time.LocalDateTime;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.OverdraftRolloverSpecificationEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class OverdraftContractDto {
    
     @NotNull(message = "Product Id cannot be null")
    private UUID productId;

    @NotNull(message = "Customer Id cannot be null")
    private UUID customerId;

    @NotNull(message = "Account Number cannot be null")
    private String accountNumber;

    private BigDecimal interestRate;

    private BigDecimal penalRate;

    private BigDecimal overdraftLimit;

    private Integer tenor; 

    private LoanTenorPeriod tenorPeriod;

    private OverdraftRolloverSpecificationEnum rolloverSpecification;

    private UUID initiatedById;
    private String initiatedByName;
    private UUID approvedById;
    private String approvedByName;

    private LocalDateTime expiryDate;

    private ChargeRequestDtoWrapper charges;
}

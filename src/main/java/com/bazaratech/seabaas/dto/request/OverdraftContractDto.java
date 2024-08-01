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

    @NotNull(message = "Interest Rate cannot be null")
    private BigDecimal interestRate;

    @NotNull(message = "Penal Rate cannot be null")
    private BigDecimal penalRate;

    @NotNull(message = "Overdraft limit cannot be null")
    private BigDecimal overdraftLimit;

    @NotNull(message = "Tenor cannot be null")
    private Integer tenor; 

    @NotNull(message = "Tenor period cannot be null")
    private LoanTenorPeriod tenorPeriod;

    @NotNull(message = "Rollover specification cannot be null")
    private OverdraftRolloverSpecificationEnum rolloverSpecification;

    private UUID initiatedById;
    private String initiatedByName;
    private UUID approvedById;
    private String approvedByName;

    @NotNull(message = "Expiry date cannot be null")
    private LocalDateTime expiryDate;

    @NotNull(message = "Charges cannot be null")
    private ChargeRequestDtoWrapper charges;
}

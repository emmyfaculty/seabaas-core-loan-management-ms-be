package com.bazaratech.seabaas.dto.request;
import java.math.BigDecimal;
import java.time.LocalDate;

import java.util.UUID;

import java.time.LocalDateTime;
import java.util.UUID;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.enums.OverdraftRolloverSpecificationEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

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

    @NotNull(message = "Initated By Id cannot be null")
    private UUID initiatedById;

    @NotNull(message = "Initated By Name cannot be null")
    private String initiatedByName;

    @NotNull(message = "Approved By Id cannot be null")
    private UUID approvedById;
    
    @NotNull(message = "Approved By Name cannot be null")
    private String approvedByName;

    private LocalDate expiryDate;

    private ChargeRequestDtoWrapper charges;

    private String CRMS;

    private OverdraftContractStatus status;
}

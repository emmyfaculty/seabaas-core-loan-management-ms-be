package com.bazaratech.seabaas.dto.request;
import java.util.UUID;

import org.springframework.cglib.core.Local;
import java.time.LocalDateTime;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class OverdraftContractDto {
    
    private UUID productId;
    private UUID customerId;
    private String accountNumber;
    private Integer interestRate;
    private Double overdraftLimit;
    private Integer tenor; 
    private LoanTenorPeriod tenorPeriod;
    private UUID initiatedById;
    private String initiatedByName;
    private UUID approvedById;
    private String approvedByName;
    private LocalDateTime expiryDate;
}

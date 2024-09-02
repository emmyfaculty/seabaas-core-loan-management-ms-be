package com.bazaratech.seabaas.dto.request;

import java.math.BigDecimal;
import java.util.UUID;

import com.bazaratech.seabaas.enums.OverdraftTransactionTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class OverdraftTransactionDto {
    
    private UUID customerId;
    private String accountNumber;
    private BigDecimal amount;
    private OverdraftTransactionTypeEnum transactionType;
    private String transactionId;
    private String narration;

}

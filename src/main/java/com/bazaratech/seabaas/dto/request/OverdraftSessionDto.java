package com.bazaratech.seabaas.dto.request;

import java.sql.Timestamp;
import java.util.UUID;

import com.bazaratech.seabaas.enums.OverdraftTransactionTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.Column;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class OverdraftSessionDto {
    
    private UUID customerId;
    private String accountNumber;
    private UUID accountUUID;
    private Double amount;
    private OverdraftTransactionTypeEnum transactionType;

}

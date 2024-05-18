package com.bazaratech.seabaas.dto.request;

import java.sql.Timestamp;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.TemporalType;

public class OverdraftContractDto {
    
    private UUID productId;
    private UUID customerId;
    private String accountNumber;
    private UUID accountUUID;
    private String interestRate;
    private Double overdraftLimit;

}

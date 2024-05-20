package com.bazaratech.seabaas.dto.request;

import java.sql.Timestamp;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.Column;
import jakarta.persistence.TemporalType;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class OverdraftContractDto {
    
    private UUID productId;
    private UUID customerId;
    private String accountNumber;
    private UUID accountUUID;
    private Integer interestRate;
    private Double overdraftLimit;

}

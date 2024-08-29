package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EODOverdraftLogObjectDto {

    @JsonProperty("ContractId")
    private UUID contractId;
    
    @JsonProperty("AccountNumber")
    private String accountNumber;

    @JsonProperty("ReasonForFailure")
    private String reasonForFailure;

    @JsonProperty("CalculatedInterest")
    private BigDecimal calculatedInterest;

    @JsonProperty("InterestAccrualLedgerCode")
    private String interestAccrualLedgerCode;
}

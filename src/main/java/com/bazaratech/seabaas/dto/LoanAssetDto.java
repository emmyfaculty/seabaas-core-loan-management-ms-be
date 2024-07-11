package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Lob;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanAssetDto {
    private UUID id;
    private BigDecimal assetValue;
    private String fileUrl;
    private UUID requestId;
    private UUID loanId;
    private String documentName;
    private UUID documentId;
    private String description;
    private UUID cashInvestmentBookingId;
    private Boolean isCashCollateral;
    private UUID documentReferenceId;
    private String contractId;
}

package com.bazaratech.seabaas.corporate.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CorporateLoanAssetDto {
    private UUID id;
    private UUID assetId;
    private String assetName;
    private BigDecimal assetValue;
    private String address;
    private String fileName;
    private String fileUrl;
    private UUID loanId;
    private UUID collateralId;
    private String documentContent;
    private String collateralType;
}

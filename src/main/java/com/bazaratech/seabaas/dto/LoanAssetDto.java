package com.bazaratech.seabaas.dto;

import jakarta.persistence.Lob;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class LoanAssetDto {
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
}

package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class LoanAssetDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String assetId;
    private String assetName;
    private BigDecimal assetValue;
    private String address;
    private String fileName;
    private String fileUrl;

    // Reference to LoanModel
    private UUID loanId;

}

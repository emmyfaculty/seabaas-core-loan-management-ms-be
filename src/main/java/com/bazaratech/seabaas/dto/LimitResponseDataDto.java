package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public class LimitResponseDataDto {
    private String customerCategory;
    private String productTypes;
    private BigDecimal allowedAmount;
    private String createdById;
    private String createdBy;
    private String lastModifiedById;
    private String lastModifiedBy;
    private String id;
}

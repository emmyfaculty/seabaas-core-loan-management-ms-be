package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustomerObligorLimitDto implements Serializable {

    private String customerId;
    private String customerCategory;
    private BigDecimal totalCreditAmount;
    private BigDecimal obligorLimit;

    private String justification;
}

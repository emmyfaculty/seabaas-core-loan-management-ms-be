package com.bazaratech.seabaas.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@Builder
public class CustomerObligorLimitDto implements Serializable {

    private String customerId;
    private String customerCategory;
    private BigDecimal obligorLimit;
}

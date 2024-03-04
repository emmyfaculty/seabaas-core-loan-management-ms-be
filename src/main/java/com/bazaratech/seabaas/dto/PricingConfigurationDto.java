package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Date;
import java.util.UUID;

@Getter
@Setter
public class PricingConfigurationDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String intCalcMethod;
    private String intComputeDays;
    private Object intRateConfigBand;
    private Date deletedDate;
    private Object deletedById;
    private String deleteBy;

    private ProductDto productId;

}

package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.sql.Date;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class PricingConfigurationDto {
    private String id;
    private String productId;
    private int status;
    private String pricingMethod;
    private double interestRate;
    private double penaltyRate;
    private double fee;
    private double otherCharge;
    private String penaltyApplicablePeriod;
    private String feeApplicablePeriod;
    private String otherChargeApplicablePeriod;
    private boolean isDraft;
    private boolean isDeleted;
    private String createdBy;
    private Date dateCreated;
    private String lastModifiedBy;
    private Date lastModifiedDate;
    }

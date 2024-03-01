package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;
@Getter
@Setter
public class ProductDto {
    private UUID id;
    private String name;
    private String description;
    private String code;
    private String type;
    private String typeId;
    private String category;
    private String categoryId;
    private String subCategory;
    private String subCategoryId;
    private String currency;
    private String currencyId;
    private int maxLoanTenure;
    private String maxLoanTenurePeriod;
    private int minLoanTenure;
    private String minLoanTenurePeriod;
    private BigDecimal minLoanPrincipal;
    private BigDecimal maxLoanPrincipal;
    private int minInterestRate;
    private int maxInterestRate;
    private boolean allowMultipleReq;
    private boolean isDraft;
    private String status;
    private String requestStatus;
    private String createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private LocalDateTime approvedDate;
    private String tenantId;
    private LocalDateTime deletedDate;
    private String deletedById;
    private String deleteBy;
    private int currentStep;
    private String customerCategory;
    private boolean isNotificationEnabled;
    private String oldData;
    private String supportingDocument;
    private Collection<LoanDto> loanCollection;
    //private Collection<ChargesTaxesPenaltyDto> chargesTaxesPenaltyCollection;
    //private Collection<ProductActivityDto> productActivityCollection;
    //private Collection<AccountingEntryDto> accountingEntryCollection;
    //private Collection<ProductEligibilityCriteriaDto> productEligibilityCriteriaCollection;
    //private Collection<PricingConfigurationDto> pricingConfigurationCollection;
}

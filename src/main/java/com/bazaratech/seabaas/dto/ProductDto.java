package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.UUID;

/**
 * DTO class for transferring Product data.
 *
 * Note: This class does not contain JPA annotations and database-related details.
 * It is meant to represent the data for transfer between layers.
 *
 * @author sakawabob
 */
@Getter
@Setter
public class ProductDto {
    private UUID id;
    private String name;
    private String description;
    private String code;
    private String type;
    private UUID typeId;
    private String category;
    private UUID categoryId;
    private String subCategory;
    private UUID subCategoryId;
    private String currency;
    private UUID currencyId;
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
    private UUID createdById;
    private String createdBy;
    private Timestamp dateCreated;
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private Timestamp lastModifiedDate;
    private String approvedBy;
    private UUID approvedById;
    private Timestamp approvedDate;
    private String tenantId;
    private Timestamp deletedDate;
    private UUID deletedById;
    private String deleteBy;
    private int currentStep;
    private String customerCategory;
    private boolean isNotificationEnabled;
    private String oldData;
    private String supportingDocument;

    @JsonManagedReference
    @JsonIgnoreProperties("productId")
    private Collection<LoanDto> loanCollection;

    @JsonManagedReference
    private Collection<ChargesTaxesPenaltyDto> chargesTaxesPenaltyCollection;

    @JsonManagedReference
    private Collection<ProductActivityDto> productActivityCollection;

    @JsonManagedReference
    private Collection<AccountingEntryDto> accountingEntryCollection;

    @JsonManagedReference
    private Collection<ProductEligibilityCriteriaDto> productEligibilityCriteriaCollection;

    @JsonManagedReference
    private Collection<PricingConfigurationDto> pricingConfigurationCollection;

}

package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.model.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Date;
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
    private Date dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private Date lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private Date approvedDate;
    private String tenantId;
    private Date deletedDate;
    private String deletedById;
    private String deleteBy;
    private int currentStep;
    private String customerCategory;
    private boolean isNotificationEnabled;
    private String oldData;
    private String supportingDocument;
    private Collection<ProductActivityModel> productActivityCollection;
    private Collection<ProductEligibilityCriteriaModel> productEligibilityCriteriaCollection;
    private Collection<ChargesTaxesPenaltyModel> chargesTaxesPenaltyCollection;
    private Collection<AccountingEntryModel> accountingEntryCollection;
    private Collection<PricingConfigurationModel> pricingConfigurationCollection;
    private Collection<LoanModel> loanCollection;
}

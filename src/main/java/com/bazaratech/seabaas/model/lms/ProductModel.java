package com.bazaratech.seabaas.model.lms;

import com.bazaratech.seabaas.enums.ActivityStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.LoanTenurePeriod;
import com.bazaratech.seabaas.util.converters.LoanTenorPeriodConverter;
import com.bazaratech.seabaas.util.converters.LoanTenurePeriodConverter;
import lombok.*;
import jakarta.persistence.*;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "cf_Product")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductModel {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "Id", columnDefinition = "BINARY(16)")
    private UUID Id;

    @Column(name = "Name", nullable = false)
    private String Name;

    @Column(name = "Description", nullable = false)
    private String Description;

    @Column(name = "Currency", nullable = false)
    private String Currency;

    @Column(name = "CurrencyId", nullable = false)
    private UUID CurrencyId;

    @Column(name = "MaxLoanTenure", nullable = false)
    private BigDecimal MaxLoanTenure;



//    @Convert(converter = LoanTenurePeriodConverter.class)
//    @Enumerated(EnumType.STRING)
    @Column(name = "MaxLoanTenurePeriod")
    private String MaxLoanTenurePeriod;

    @Column(name = "MinLoanTenure", nullable = false)
    private BigDecimal MinLoanTenure;


//    @Convert(converter = LoanTenurePeriodConverter.class)
//    @Enumerated(EnumType.STRING)
    @Column(name = "MinLoanTenurePeriod")
    private String MinLoanTenurePeriod;
//    private LoanTenurePeriod MinLoanTenurePeriod;

    @Column(name = "MinLoanPrincipal", nullable = false)
    private BigDecimal MinLoanPrincipal;

    @Column(name = "MaxLoanPrincipal", nullable = false)
    private BigDecimal MaxLoanPrincipal;

    @Column(name = "IsInterestRequired", nullable = false)
    private boolean IsInterestRequired;

    @Column(name = "HasPenalty", nullable = false)
    private boolean HasPenalty;

    @Column(name = "MinInterestRate")
    private BigDecimal MinInterestRate;

    @Column(name = "MaxInterestRate")
    private BigDecimal MaxInterestRate;

    @Column(name = "AllowMultipleReq", nullable = false)
    private boolean AllowMultipleReq;

    @Column(name = "TenantId", nullable = false)
    private String TenantId;

    @Column(name = "CustomerCategory", nullable = false)
    private String CustomerCategory;

    @Column(name = "IsActive", nullable = false)
    private boolean IsActive;

    @Column(name = "IsNotificationEnabled", nullable = false)
    private boolean IsNotificationEnabled;

    @Column(name = "IsUserSuperAdmin", nullable = false)
    private boolean IsUserSuperAdmin;

    @Column(name = "Branch")
    private String Branch;

    @Column(name = "BranchCode")
    private String BranchCode;

    @Column(name = "CapitalizeInterest")
    private String CapitalizeInterest;

    @Column(name = "PortfolioLimit")
    private BigDecimal PortfolioLimit;

    @Column(name = "CreatedBy", nullable = false)
    private String CreatedBy;

    @Column(name = "CreatedById", nullable = false)
    private UUID CreatedById;

    @Column(name = "DateCreated", nullable = false)
    private LocalDateTime DateCreated;

    @Column(name = "LastModifiedBy", nullable = false)
    private String LastModifiedBy;

    @Column(name = "LastModifiedDate", nullable = false)
    private LocalDateTime LastModifiedDate;

    @Column(name = "LastModifiedById", nullable = false)
    private UUID LastModifiedById;

//    @Enumerated(EnumType.STRING)
    @Column(name = "Status", nullable = false)
//    private ActivityStatus Status;
    private String Status;

    @Column(name = "PricingConfigurationId", nullable = false)
    private UUID PricingConfigurationId;

    @Column(name = "ProductCategoryId", nullable = false)
    private UUID ProductCategoryId;

    @Column(name = "ProductEligibilityCriteriaId", nullable = false)
    private UUID ProductEligibilityCriteriaId;

    @Column(name = "ChargeAndTaxId", nullable = false)
    private UUID ChargeAndTaxId;

    // One-to-many relationships (adjust mappedBy as needed based on your child entity's property name)
//    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
//    private List<ProductRequest> cfProductRequests = new ArrayList<>();
//
//    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
//    private List<ProductActivity> cfProductActivities = new ArrayList<>();
//
//    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
//    private List<AccountingEntry> cfAccountingEntries = new ArrayList<>();

    // Many-to-one relationships – note that we tie the foreign key field and the association.
    // Setting insertable = false/updatable = false ensures that changes to the association
    // don’t conflict with the separately mapped foreign key field.
//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "pricing_configuration_id", insertable = false, updatable = false)
//    private PricingConfiguration cfPricingConfiguration;
//
//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "product_category_id", insertable = false, updatable = false)
//    private ProductCategory cfProductCategory;
//
//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "product_eligibility_criteria_id", insertable = false, updatable = false)
//    private ProductEligibilityCriteria cfProductEligibilityCriteria;
//
//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "charge_and_tax_id", insertable = false, updatable = false)
//    private ChargeAndTax cfChargeAndTax;
}

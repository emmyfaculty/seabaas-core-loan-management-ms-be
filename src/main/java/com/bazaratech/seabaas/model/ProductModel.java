package com.bazaratech.seabaas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "product")
@Getter
@Setter
public class ProductModel implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "Name")
    private String name;
    @Column(name = "Description")
    private String description;
    @Column(name = "Code")
    private String code;
    @Column(name = "Type")
    private String type;
    @Lob
    @Column(name = "TypeId")
    private String typeId;
    @Column(name = "Category")
    private String category;
    @Lob
    @Column(name = "CategoryId")
    private String categoryId;
    @Column(name = "SubCategory")
    private String subCategory;
    @Lob
    @Column(name = "SubCategoryId")
    private String subCategoryId;
    @Basic(optional = false)
    @Column(name = "Currency")
    private String currency;
    @Basic(optional = false)
    @Lob
    @Column(name = "CurrencyId")
    private String currencyId;
    @Basic(optional = false)
    @Column(name = "MaxLoanTenure")
    private int maxLoanTenure;
    @Basic(optional = false)
    @Column(name = "MaxLoanTenurePeriod")
    private String maxLoanTenurePeriod;
    @Basic(optional = false)
    @Column(name = "MinLoanTenure")
    private int minLoanTenure;
    @Basic(optional = false)
    @Column(name = "MinLoanTenurePeriod")
    private String minLoanTenurePeriod;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Basic(optional = false)
    @Column(name = "MinLoanPrincipal")
    private BigDecimal minLoanPrincipal;
    @Basic(optional = false)
    @Column(name = "MaxLoanPrincipal")
    private BigDecimal maxLoanPrincipal;
    @Basic(optional = false)
    @Column(name = "MinInterestRate")
    private int minInterestRate;
    @Basic(optional = false)
    @Column(name = "MaxInterestRate")
    private int maxInterestRate;
    @Basic(optional = false)
    @Column(name = "AllowMultipleReq")
    private boolean allowMultipleReq;
    @Basic(optional = false)
    @Column(name = "IsDraft")
    private boolean isDraft;
    @Column(name = "Status")
    private String status;
    @Column(name = "RequestStatus")
    private String requestStatus;
    @Basic(optional = false)
    @Lob
    @Column(name = "CreatedById")
    private String createdById;
    @Basic(optional = false)
    @Column(name = "CreatedBy")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "DateCreated")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dateCreated;
    @Lob
    @Column(name = "LastModifiedById")
    private String lastModifiedById;
    @Column(name = "LastModifiedBy")
    private String lastModifiedBy;
    @Column(name = "LastModifiedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lastModifiedDate;
    @Column(name = "ApprovedBy")
    private String approvedBy;
    @Lob
    @Column(name = "ApprovedById")
    private String approvedById;
    @Column(name = "ApprovedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date approvedDate;
    @Column(name = "TenantId")
    private String tenantId;
    @Column(name = "DeletedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date deletedDate;
    @Lob
    @Column(name = "DeletedById")
    private String deletedById;
    @Column(name = "DeleteBy")
    private String deleteBy;
    @Basic(optional = false)
    @Column(name = "CurrentStep")
    private int currentStep;
    @Column(name = "CustomerCategory")
    private String customerCategory;
    @Basic(optional = false)
    @Column(name = "IsNotificationEnabled")
    private boolean isNotificationEnabled;
    @Column(name = "OldData")
    private String oldData;
    @Column(name = "SupportingDocument")
    private String supportingDocument;

    @OneToMany(mappedBy = "productId")
    private Collection<ProductActivityModel> productActivityCollection;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<ProductEligibilityCriteriaModel> productEligibilityCriteriaCollection;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<ChargesTaxesPenaltyModel> chargesTaxesPenaltyCollection;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<AccountingEntryModel> accountingEntryCollection;

    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<PricingConfigurationModel> pricingConfigurationCollection;

    @OneToMany(mappedBy = "productId")
    private Collection<LoanModel> loanCollection;
}

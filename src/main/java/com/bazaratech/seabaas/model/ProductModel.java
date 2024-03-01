package com.bazaratech.seabaas.model;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Collection;

import java.util.UUID;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "product")
@Getter
@Setter
@JsonIdentityInfo(generator = ObjectIdGenerators.PropertyGenerator.class, property = "id")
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
    @Column(name = "name")
    private String name;
    @Column(name = "description")
    private String description;
    @Column(name = "code")
    private String code;
    @Column(name = "type")
    private String type;
    @Lob
    @Column(name = "type_id")
    private UUID typeId;
    @Column(name = "category")
    private String category;
    @Lob
    @Column(name = "category_id")
    private UUID categoryId;
    @Column(name = "sub_category")
    private String subCategory;
    @Lob
    @Column(name = "sub_category_id")
    private UUID subCategoryId;
    @Basic(optional = false)
    @Column(name = "currency")
    private String currency;
    @Basic(optional = false)
    @Lob
    @Column(name = "currency_id")
    private UUID currencyId;
    @Basic(optional = false)
    @Column(name = "max_loan_tenure")
    private int maxLoanTenure;
    @Basic(optional = false)
    @Column(name = "max_loan_tenure_period")
    private String maxLoanTenurePeriod;
    @Basic(optional = false)
    @Column(name = "min_loan_tenure")
    private int minLoanTenure;
    @Basic(optional = false)
    @Column(name = "min_loan_tenure_period")
    private String minLoanTenurePeriod;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Basic(optional = false)
    @Column(name = "min_loan_principal")
    private BigDecimal minLoanPrincipal;
    @Basic(optional = false)
    @Column(name = "max_loan_principal")
    private BigDecimal maxLoanPrincipal;
    @Basic(optional = false)
    @Column(name = "min_interest_rate")
    private int minInterestRate;
    @Basic(optional = false)
    @Column(name = "max_interest_rate")
    private int maxInterestRate;
    @Basic(optional = false)
    @Column(name = "allow_multiple_req")
    private boolean allowMultipleReq;
    @Basic(optional = false)
    @Column(name = "is_draft")
    private boolean isDraft;
    @Column(name = "status")
    private String status;
    @Column(name = "request_status")
    private String requestStatus;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private UUID createdById;
    @Basic(optional = false)
    @Column(name = "created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp dateCreated;
    @Lob
    @Column(name = "last_modified_by_id")
    private UUID lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp lastModifiedDate;
    @Column(name = "approved_by")
    private String approvedBy;
    @Lob
    @Column(name = "approved_by_id")
    private UUID approvedById;
    @Column(name = "approved_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp approvedDate;
    @Column(name = "tenant_id")
    private String tenantId;
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private Timestamp deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private UUID deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @Basic(optional = false)
    @Column(name = "current_step")
    private int currentStep;
    @Column(name = "customer_category")
    private String customerCategory;
    @Basic(optional = false)
    @Column(name = "is_notification_enabled")
    private boolean isNotificationEnabled;
    @Column(name = "old_data")
    private String oldData;
    @Column(name = "supporting_document")
    private String supportingDocument;
    @JsonManagedReference
    @OneToMany(mappedBy = "productId")
    private Collection<LoanModel> loanCollection;
    @JsonManagedReference
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<ChargesTaxesPenaltyModel> chargesTaxesPenaltyCollection;
    @JsonManagedReference
    @OneToMany(mappedBy = "productId")
    private Collection<ProductActivityModel> productActivityCollection;
    @JsonManagedReference
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<AccountingEntryModel> accountingEntryCollection;
    @JsonManagedReference
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<ProductEligibilityCriteriaModel> productEligibilityCriteriaCollection;
    @JsonManagedReference
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productId")
    private Collection<PricingConfigurationModel> pricingConfigurationCollection;
}

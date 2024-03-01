package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;

import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "product_eligibility_criteria")
@Getter
@Setter
public class ProductEligibilityCriteriaModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;
    @Column(name = "status")
    private String status;
    @Column(name = "earn_type")
    private String earnType;
    @Column(name = "earn_value")
    private BigDecimal earnValue;
    @Basic(optional = false)
    @Column(name = "earn_period_value")
    private int earnPeriodValue;
    @Column(name = "earn_period")
    private String earnPeriod;
    @Basic(optional = false)
    @Column(name = "require_earning")
    private boolean requireEarning;
    @Basic(optional = false)
    @Column(name = "require_equity_contrib")
    private boolean requireEquityContrib;
    @Column(name = "equity_contrib_type")
    private String equityContribType;
    @Basic(optional = false)
    @Column(name = "contribution_value_from")
    private BigDecimal contributionValueFrom;
    @Basic(optional = false)
    @Column(name = "contribution_value_to")
    private BigDecimal contributionValueTo;
    @Basic(optional = false)
    @Column(name = "require_security")
    private boolean requireSecurity;
    @Basic(optional = false)
    @Column(name = "require_other_eligibility_criteria")
    private boolean requireOtherEligibilityCriteria;
    @Basic(optional = false)
    @Column(name = "has_eligibility")
    private boolean hasEligibility;
    @Basic(optional = false)
    @Column(name = "is_draft")
    private boolean isDraft;
    @Column(name = "deleted_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;
    @Lob
    @Column(name = "deleted_by_id")
    private String deletedById;
    @Column(name = "delete_by")
    private String deleteBy;
    @Column(name = "approved_by")
    private String approvedBy;
    @Lob
    @Column(name = "approved_by_id")
    private String approvedById;
    @Column(name = "approved_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime approvedDate;
    @Lob
    @Column(name = "last_modified_by_id")
    private String lastModifiedById;
    @Column(name = "last_modified_by")
    private String lastModifiedBy;
    @Column(name = "last_modified_date")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;
    @Basic(optional = false)
    @Lob
    @Column(name = "created_by_id")
    private String createdById;
    @Basic(optional = false)
    @Column(name = "created_by")
    private String createdBy;
    @Basic(optional = false)
    @Column(name = "date_created")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime dateCreated;
    @Column(name = "tenant_id")
    private String tenantId;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productEligibilityCriteriaId")
    private Collection<EligibilityCriteriaSecurityDocModel> eligibilityCriteriaSecurityDocCollection;
    @JoinColumn(name = "product_id", referencedColumnName = "id")
    @ManyToOne(optional = false)
    private ProductModel productId;
}

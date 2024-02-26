package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Date;

import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.CascadeType;
import lombok.Getter;
import lombok.Setter;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "producteligibilitycriteria")
@Getter
@Setter
public class ProductEligibilityCriteriaModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private String id;
    @Column(name = "Status")
    private String status;
    @Column(name = "EarnType")
    private String earnType;
    @Column(name = "EarnValue")
    private BigDecimal earnValue;
    @Basic(optional = false)
    @Column(name = "EarnPeriodValue")
    private int earnPeriodValue;
    @Column(name = "EarnPeriod")
    private String earnPeriod;
    @Basic(optional = false)
    @Column(name = "RequireEarning")
    private boolean requireEarning;
    @Basic(optional = false)
    @Column(name = "RequireEquityContrib")
    private boolean requireEquityContrib;
    @Column(name = "EquityContribType")
    private String equityContribType;
    @Basic(optional = false)
    @Column(name = "ContributionValueFrom")
    private BigDecimal contributionValueFrom;
    @Basic(optional = false)
    @Column(name = "ContributionValueTo")
    private BigDecimal contributionValueTo;
    @Basic(optional = false)
    @Column(name = "RequireSecurity")
    private boolean requireSecurity;
    @Basic(optional = false)
    @Column(name = "RequireOtherEligibilityCriteria")
    private boolean requireOtherEligibilityCriteria;
    @Basic(optional = false)
    @Column(name = "HasEligibility")
    private boolean hasEligibility;
    @Basic(optional = false)
    @Column(name = "IsDraft")
    private boolean isDraft;
    @Column(name = "DeletedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date deletedDate;
    @Lob
    @Column(name = "DeletedById")
    private String deletedById;
    @Column(name = "DeleteBy")
    private String deleteBy;
    @Column(name = "ApprovedBy")
    private String approvedBy;
    @Lob
    @Column(name = "ApprovedById")
    private String approvedById;
    @Column(name = "ApprovedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date approvedDate;
    @Lob
    @Column(name = "LastModifiedById")
    private String lastModifiedById;
    @Column(name = "LastModifiedBy")
    private String lastModifiedBy;
    @Column(name = "LastModifiedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lastModifiedDate;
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
    @Column(name = "TenantId")
    private String tenantId;
    @JoinColumn(name = "ProductId", referencedColumnName = "Id")
    @ManyToOne(optional = false)
    private ProductModel productId;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "productEligibilityCriteriaId")
    private Collection<EligibilityCriteriaSecurityDocModel> eligibilityCriteriaSecurityDocCollection;
}

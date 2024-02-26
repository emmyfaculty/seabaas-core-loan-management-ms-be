package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.CascadeType;
import lombok.Getter;
import lombok.Setter;

/**
 *
 * @author sakawabob
 */
@Entity
@Table(name = "loan")
@Getter
@Setter
public class LoanModel implements Serializable {
    private static final long serialVersionUID = 1L;
    @Id
    @Basic(optional = false)
    @Lob
    @Column(name = "Id")
    private UUID id;
    @Basic(optional = false)
    @Column(name = "CustomerName")
    private String customerName;
    @Basic(optional = false)
    @Column(name = "CustomerId")
    private UUID customerId;
    @Basic(optional = false)
    @Column(name = "AcctNo")
    private String acctNo;
    @Basic(optional = false)
    @Column(name = "BVN")
    private String bvn;
    @Column(name = "ProductPurpose")
    private String productPurpose;
    // @Max(value=?)  @Min(value=?)//if you know range of your decimal fields consider using these annotations to enforce field validation
    @Column(name = "Principal")
    private BigDecimal principal;
    @Column(name = "InterestRate")
    private Integer interestRate;
    @Column(name = "TenorValue")
    private Integer tenorValue;
    @Column(name = "TenorPeriod")
    private String tenorPeriod;
    @Column(name = "IsMoratoriumReq")
    private Boolean isMoratoriumReq;
    @Column(name = "MoratoriumValue")
    private Integer moratoriumValue;
    @Column(name = "MoratoriumPeriod")
    private String moratoriumPeriod;
    @Column(name = "MoratoriumDuration")
    private String moratoriumDuration;
    @Column(name = "IsGraceReq")
    private Boolean isGraceReq;
    @Column(name = "GraceValue")
    private Integer graceValue;
    @Column(name = "GracePeriod")
    private String gracePeriod;
    @Column(name = "DisburseMethd")
    private String disburseMethd;
    @Column(name = "DisburseAcct")
    private String disburseAcct;
    @Column(name = "DisburseDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date disburseDate;
    @Column(name = "OtherAcctNo")
    private String otherAcctNo;
    @Column(name = "IsDisburseNotReq")
    private Boolean isDisburseNotReq;
    @Column(name = "NotificationChannel")
    private String notificationChannel;
    @Column(name = "RepaymentChannel")
    private String repaymentChannel;
    @Column(name = "RepaymentSource")
    private String repaymentSource;
    @Column(name = "RepaymentAcct")
    private String repaymentAcct;
    @Column(name = "Status")
    private String status;
    @Column(name = "TenantId")
    private String tenantId;
    @Basic(optional = false)
    @Column(name = "CreatedBy")
    private String createdBy;
    @Basic(optional = false)
    @Lob
    @Column(name = "CreatedById")
    private UUID createdById;
    @Basic(optional = false)
    @Column(name = "DateCreated")
    @Temporal(TemporalType.TIMESTAMP)
    private Date dateCreated;
    @Lob
    @Column(name = "LastModifiedById")
    private UUID lastModifiedById;
    @Column(name = "LastModifiedBy")
    private String lastModifiedBy;
    @Column(name = "LastModifiedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date lastModifiedDate;
    @Column(name = "ApprovedBy")
    private String approvedBy;
    @Lob
    @Column(name = "ApprovedById")
    private UUID approvedById;
    @Column(name = "ApprovedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date approvedDate;
    @Column(name = "DeletedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private Date deletedDate;
    @Lob
    @Column(name = "DeletedById")
    private UUID deletedById;
    @Column(name = "DeleteBy")
    private String deleteBy;
    @Column(name = "RequestStatus")
    private String requestStatus;
    @Column(name = "EquityContribution")
    private BigInteger equityContribution;
    @Column(name = "RepaymentFrequency")
    private String repaymentFrequency;
    @Column(name = "RepaymentFrequencyPeriod")
    private String repaymentFrequencyPeriod;
    @Column(name = "RepaymentFrequencyStartDate")
    private String repaymentFrequencyStartDate;
    @Column(name = "RepaymentFrequencyValue")
    private String repaymentFrequencyValue;
    @Column(name = "RepaymentPattern")
    private String repaymentPattern;
    @Column(name = "DisbursementAccountLedgerId")
    private String disbursementAccountLedgerId;
    @Basic(optional = false)
    @Column(name = "CustomerCategory")
    private String customerCategory;
    @Basic(optional = false)
    @Column(name = "LoanAccount")
    private String loanAccount;
    @Column(name = "OldData")
    private String oldData;
    @Basic(optional = false)
    @Column(name = "IsNotificationEnabled")
    private boolean isNotificationEnabled;
    @Column(name = "SupportingDocument")
    private String supportingDocument;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanRepaymentActivityModel> loanRepaymentActivityCollection;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "loanId")
    private Collection<InterestAccrualActivityModel> interestAccrualActivityCollection;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanAssetModel> loanAssetCollection;
    @JoinColumn(name = "ProductId", referencedColumnName = "Id")
    @ManyToOne
    private ProductModel productId;
    @OneToOne(cascade = CascadeType.ALL, mappedBy = "loanId")
    private LoanDefaultersModel loanDefaulters;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanReconciliationActivityModel> loanReconciliationActivityCollection;
    @OneToMany(mappedBy = "loanId")
    private Collection<LoanRepaymentScheduleModel> loanRepaymentScheduleCollection;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "loanId")
    private Collection<DisburseLoanDetailsModel> disburseLoanDetailsCollection;
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "loanId")
    private Collection<LoanActivityModel> loanActivityCollection;
}

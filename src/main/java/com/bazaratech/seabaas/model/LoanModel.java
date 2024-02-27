package com.bazaratech.seabaas.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Collection;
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
@Table(name = "Loan")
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
    @Column(name = "customerName")
    private String customerName;
    @Basic(optional = false)
    @Column(name = "customerId")
    private UUID customerId;
    @Basic(optional = false)
    @Column(name = "acctNo")
    private String acctNo;
    @Basic(optional = false)
    @Column(name = "BVN")
    private String bvn;
    @Column(name = "productPurpose")
    private String productPurpose;
    @Column(name = "Principal")
    private BigDecimal principal;
    @Column(name = "interestRate")
    private Integer interestRate;
    @Column(name = "tenorValue")
    private Integer tenorValue;
    @Column(name = "tenorPeriod")
    private String tenorPeriod;
    @Column(name = "isMoratoriumReq")
    private Boolean isMoratoriumReq;
    @Column(name = "moratoriumValue")
    private Integer moratoriumValue;
    @Column(name = "moratoriumPeriod")
    private String moratoriumPeriod;
    @Column(name = "moratoriumDuration")
    private String moratoriumDuration;
    @Column(name = "isGraceReq")
    private Boolean isGraceReq;
    @Column(name = "graceValue")
    private Integer graceValue;
    @Column(name = "gracePeriod")
    private String gracePeriod;
    @Column(name = "disburseMethd")
    private String disburseMethd;
    @Column(name = "disburseAcct")
    private String disburseAcct;
    @Column(name = "disburseDate")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime disburseDate;
    @Column(name = "otherAcctNo")
    private String otherAcctNo;
    @Column(name = "isDisburseNotReq")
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
    private LocalDateTime dateCreated;
    @Lob
    @Column(name = "LastModifiedById")
    private UUID lastModifiedById;
    @Column(name = "LastModifiedBy")
    private String lastModifiedBy;
    @Column(name = "LastModifiedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime lastModifiedDate;
    @Column(name = "ApprovedBy")
    private String approvedBy;
    @Lob
    @Column(name = "ApprovedById")
    private UUID approvedById;
    @Column(name = "ApprovedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime approvedDate;
    @Column(name = "DeletedDate")
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime deletedDate;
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

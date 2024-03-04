package com.bazaratech.seabaas.dto;

import com.fasterxml.jackson.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.UUID;

@Getter
@Setter
@JsonIdentityInfo(generator = ObjectIdGenerators.PropertyGenerator.class, property = "id")
public class LoanDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String customerName;
    private String customerId;
    private String acctNo;
    private String bvn;
    private String productPurpose;
    private BigDecimal principal;
    private Integer interestRate;
    private Integer tenorValue;
    private String tenorPeriod;
    private Boolean isMoratoriumReq;
    private Integer moratoriumValue;
    private String moratoriumPeriod;
    private String moratoriumDuration;
    private Boolean isGraceReq;
    private Integer graceValue;
    private String gracePeriod;
    private String disburseMethd;
    private String disburseAcct;
    private Timestamp disburseDate;
    private String otherAcctNo;
    private Boolean isDisburseNotReq;
    private String notificationChannel;
    private String repaymentChannel;
    private String repaymentSource;
    private String repaymentAcct;
    private String status;
    private String tenantId;
    private String createdBy;
    private UUID createdById;
    private Timestamp dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private Timestamp lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private Timestamp approvedDate;
    private Timestamp deletedDate;
    private String deletedById;
    private String deleteBy;
    private String requestStatus;
    private BigInteger equityContribution;
    private String repaymentFrequency;
    private String repaymentFrequencyPeriod;
    private String repaymentFrequencyStartDate;
    private String repaymentFrequencyValue;
    private String repaymentPattern;
    private String disbursementAccountLedgerId;
    private String customerCategory;
    private String loanAccount;
    private String oldData;
    private boolean isNotificationEnabled;
    private String supportingDocument;

    // Reference to ProductModel
    @JsonIdentityReference(alwaysAsId = true)
    private UUID productId;

    /*
    // Collections
    @JsonIdentityReference(alwaysAsId = true)
    private Collection<SystemEventsAuditDto> systemEventsAuditCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private Collection<DisburseLoanDetailsDto> disburseLoanDetailsCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private Collection<InterestAccrualActivityDto> interestAccrualActivityCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private Collection<LoanRepaymentActivityDto> loanRepaymentActivityCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private Collection<LoanActivityDto> loanActivityCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private Collection<LoanReconciliationActivityDto> loanReconciliationActivityCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private Collection<LoanRepaymentScheduleDto> loanRepaymentScheduleCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private Collection<LoanAssetDto> loanAssetCollection;

    @JsonIdentityReference(alwaysAsId = true)
    private LoanDefaultersDto loanDefaulters;

     */

}

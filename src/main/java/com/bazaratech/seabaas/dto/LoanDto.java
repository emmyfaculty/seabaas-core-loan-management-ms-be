package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;

@Getter
@Setter
public class LoanDto implements Serializable {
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
    private LocalDateTime disburseDate;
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
    private LocalDateTime dateCreated;
    private String lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String approvedBy;
    private String approvedById;
    private LocalDateTime approvedDate;
    private LocalDateTime deletedDate;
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
    private Collection<SystemEventsAuditDto> systemEventsAuditCollection;
    private ProductDto productId;
    //private Collection<DisburseLoanDetailsDto> disburseLoanDetailsCollection;
    //private Collection<InterestAccrualActivityDto> interestAccrualActivityCollection;
    //private Collection<LoanRepaymentActivityDto> loanRepaymentActivityCollection;
    //private Collection<LoanActivityDto> loanActivityCollection;
    //private Collection<LoanReconciliationActivityDto> loanReconciliationActivityCollection;
    //private Collection<LoanRepaymentScheduleDto> loanRepaymentScheduleCollection;
    //private Collection<LoanAssetDto> loanAssetCollection;
    //private LoanDefaultersDto loanDefaulters;
}

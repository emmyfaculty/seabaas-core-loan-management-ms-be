package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanDto{
    private UUID loanId;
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
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private Timestamp lastModifiedDate;
    private String approvedBy;
    private UUID approvedById;
    private Timestamp approvedDate;
    private Timestamp deletedDate;
    private UUID deletedById;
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
    private String currency;
    private String channel;
    private int draftLevel;
    private LoanActivityState applicationStage;
    private String disbursementAccountSource;
    private String interestAccrualOption;
    //@JsonBackReference
    private UUID productId;

    /*
    // Collections
    @JsonManagedReference
    private Collection<SystemEventsAuditDto> systemEventsAuditCollection;

    @JsonManagedReference
    private Collection<DisburseLoanDetailsDto> disburseLoanDetailsCollection;

    @JsonManagedReference
    private Collection<InterestAccrualActivityDto> interestAccrualActivityCollection;

    @JsonManagedReference
    private Collection<LoanRepaymentActivityDto> loanRepaymentActivityCollection;

    @JsonManagedReference
    private Collection<LoanActivityDto> loanActivityCollection;

    @JsonManagedReference
    private Collection<LoanReconciliationActivityDto> loanReconciliationActivityCollection;

    @JsonManagedReference
    private Collection<LoanRepaymentScheduleDto> loanRepaymentScheduleCollection;

    @JsonManagedReference
    private Collection<LoanAssetDto> loanAssetCollection;

    @JsonManagedReference
    private LoanDefaultersDto loanDefaulters;

     */
}

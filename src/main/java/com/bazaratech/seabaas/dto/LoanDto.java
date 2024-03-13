package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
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
    @NotNull(message = "Customer name cannot be empty")
    private String customerName;

    @NotNull(message = "Customer Id cannot be empty")
    private String customerId;

    @NotNull(message = "Account number cannot be empty")
    private String acctNo;

    @NotNull(message = "BVN cannot be empty")
    private String bvn;

    @NotNull(message = "Loan purpose cannot be empty")
    private String loanPurpose;

    @NotNull(message = "Principal amount cannot be empty")
    private BigDecimal principal;

    @NotNull(message = "Interest rate cannot be empty")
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

    @NotNull(message = "Disbursement method cannot be empty")
    private String disburseMethd;

    @NotNull(message = "Disbursement account cannot be empty")
    private String disburseAcct;
    @NotNull(message = "Disbursement date cannot be empty")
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
    private BigInteger equityContribution;
    @NotNull(message = "Repayment frequency cannot be empty")
    private String repaymentFrequency;
    @NotNull(message = "Repayment frequency period cannot be empty")
    private String repaymentFrequencyPeriod;
    private String repaymentFrequencyStartDate;
    @NotNull(message = "Repayment frequency value cannot be empty")
    private String repaymentFrequencyValue;
    @NotNull(message = "Repayment pattern cannot be empty")
    private String repaymentPattern;
    @NotNull(message = "Disbursement account ledger cannot be empty")
    private String disbursementAccountLedgerId;
    private String customerCategory;
    private String loanAccount;
    private String oldData;
    private boolean isNotificationEnabled;
    private String supportingDocument;
    @NotNull(message = "Currency cannot be empty")
    private String currency;
    private String channel;
    private int draftLevel;
    private LoanActivityState applicationStage;
    @NotNull(message = "Disbursement account source cannot be empty")
    private String disbursementAccountSource;
    @NotNull(message = "Interest accrual option cannot be empty")
    private String interestAccrualOption;
    //@JsonBackReference

    @NotNull(message = "Product Id cannot be empty")
    private UUID productId;

    @NotNull(message = "Product type cannot be empty")
    private UUID productType;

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

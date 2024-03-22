package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.InterestAccrualOptionEnum;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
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
    @NotBlank(message = "Customer name cannot be empty")
    private String customerName;

    @NotBlank(message = "Customer Id cannot be empty")
    private String customerId;

    @NotBlank(message = "Account number cannot be empty")
    private String acctNo;

    @NotBlank(message = "BVN cannot be empty")
    private String bvn;

    @NotBlank(message = "Loan purpose cannot be empty")
    private String loanPurpose;

    @NotNull(message = "Principal amount cannot be empty")
    private BigDecimal principal;

    @NotNull(message = "Interest rate cannot be empty")
    private Integer interestRate;
    private Integer tenorValue;
    private LoanTenorPeriod tenorPeriod;
    private Boolean isMoratoriumReq;
    private Integer moratoriumValue;
    private String moratoriumPeriod;
    private String moratoriumDuration;
    private Boolean isGraceReq;
    private Integer graceValue;
    private String gracePeriod;

    @NotBlank(message = "Disbursement method cannot be empty")
    private DisbursementMethodEnum disburseMethod;

    @NotBlank(message = "Disbursement account cannot be empty")
    private String disburseAcct;
    @NotNull(message = "Disbursement date cannot be empty")
    private Timestamp disburseDate;
    private String otherAcctNo;
    private Boolean isDisburseNotReq;
    private String notificationChannel;
    @NotBlank(message = "Repayment channel cannot be empty")
    private String repaymentChannel;
    private String repaymentSource;
    private String repaymentAcct;
    private String status;
    private String tenantId;

    private BigInteger equityContribution;
    @NotBlank(message = "Repayment frequency cannot be empty")
    private LoanRepaymentFrequency repaymentFrequency;
    @NotBlank(message = "Repayment frequency period cannot be empty")
    private String repaymentFrequencyPeriod;
    private String repaymentFrequencyStartDate;
    @NotBlank(message = "Repayment frequency value cannot be empty")
    private String repaymentFrequencyValue;
    @NotBlank(message = "Repayment pattern cannot be empty")
    private LoanRepaymentPattern repaymentPattern;
    @NotBlank(message = "Disbursement account ledger cannot be empty")
    private String disbursementAccountLedgerId;
    private String customerCategory;
    private String oldData;
    private boolean isNotificationEnabled;
    private String supportingDocument;
    @NotBlank(message = "Currency cannot be empty")
    private String currency;
    private String channel;
    @NotBlank(message = "Disbursement account source cannot be empty")
    private DisbursementAccountSourceEnum disbursementAccountSource;
    @NotBlank(message = "Interest accrual option cannot be empty")
    private InterestAccrualOptionEnum interestAccrualOption;

    @NotNull(message = "Product Id cannot be empty")
    private UUID productId;

    @NotNull(message = "Product type cannot be empty")
    private UUID productType;
    @NotBlank(message = "Customer Branch cannot be empty")
    private String customerBranch;
    private String approverBranch;
    private String approver;
    //private boolean isLoanDraft = false;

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

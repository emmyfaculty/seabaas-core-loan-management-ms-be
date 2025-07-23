package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.*;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.*;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
@Slf4j
public class LoanResponseDto {
    private UUID requestId;
    private UUID loanId;
    private String customerName;
    private String customerId;
    private String acctNo;
    private String bvn;
    private String loanPurpose;
    private String turnOverEarnPeriod;
    private String earningType;
    private int earningDuration;
    private BigDecimal earnValue;
    private BigDecimal principal;
    private BigDecimal interestRate;
    private Integer tenorValue;
    private LoanTenorPeriod tenorPeriod;
    private Boolean isMoratoriumReq;
    private Integer moratoriumValue;
    private String moratoriumPeriod;
    private MoratoriumDuration moratoriumDuration;
    private Boolean isGraceReq;
    private Boolean isDisburseNotificationReq;
    private Integer graceValue;
    private LoanTenorPeriod gracePeriod;
    private DisbursementMethodEnum disburseMethod;
    private String disburseAcct;
    private Timestamp disburseDate;
    private BigDecimal totalAmountDisbursed;
    private String otherAcctNo;
    private Boolean isDisburseNotReq;
    private String notificationChannel;
    private String repaymentChannel;
    private RepaymentAccountSourceEnum repaymentSource;
    private String repaymentAcct;
    private LoanStatus status;
    private String tenantId;
    private BigInteger equityContribution;
    private LoanRepaymentFrequency repaymentFrequency;
    private LoanRepaymentPattern repaymentPattern;
    private String disbursementAccountLedgerId;
    private String customerCategory;
    private String oldData;
    private boolean isNotificationEnabled;
    private String supportingDocument;
    private String currency;
    private String channel;
    private List<String> emails;
    private DisbursementAccountSourceEnum disbursementAccountSource;
    private InterestAccrualOptionEnum interestAccrualOption;
    private UUID productId;
    private UUID productType;
    private String productCategoryName;
    private String productTypeName;
    private String initiatorBranch;
    private String reviewerBranch;
    private String reviewer;
    private String relationshipOfficer;
    private String relationshipOfficerName;
    private String relationshipOfficerEmail;
    private String reviewerComment;
    private Timestamp customStartDate;
    private String  customTenor;
    private LoanCustomTenorPeriod customTenorDuration;
    private InterestValueEffectiveDateEnum interestValueEffectiveDate;
    private Timestamp interestValueScheduledDate;
    private String accountUUID;
    private String customerBranch;
    private boolean tranchedDisbursementEnabled;
    @JsonProperty("isCreditLine")
    private boolean isCreditLine;
    @JsonProperty("isLoanContract")
    private boolean isLoanContract;
    private UUID creditLineId;
    private Collection<DisbursementTrancheResponseDto> disbursementTranches;
    private Timestamp valueDate;
    private Boolean isInsiderLoan;
    private UUID cashInvestmentBookingId;
    private BulletType bulletType;
    private String relationshipOfficerBranch;
    private LoanRequestType loanRequestType;
    private String crmsCode;
    private InterestRateTypeEnum interestRateType;
    private BigDecimal baseInterestRate;
    private BigDecimal interestRateSpread;
    private String changedColumns;
    private UUID performanceCategoryId;
    private String performanceCategoryName;
    private boolean isApplyDefaultProductFees;
    private String performanceCategoryGroup;
    private String loanOriginatingStaff;
    private String loanOriginatingBranch;
}

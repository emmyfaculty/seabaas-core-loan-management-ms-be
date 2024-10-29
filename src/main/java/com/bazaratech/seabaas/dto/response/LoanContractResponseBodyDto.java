package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.*;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanContractResponseBodyDto {

    private String customerName;
    private String customerId;
    private String acctNo;
    private String bvn;
    private String customerNumber;
    private String loanPurpose;
    private String turnOverEarnPeriod;
    private String earningType;
    private LoanRequestType loanRequestType;
    private BigDecimal disburseAmount;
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
    private Integer graceValue;
    private LoanTenorPeriod gracePeriod;
    private DisbursementMethodEnum disburseMethod;
    private String disburseAcct;
    private Timestamp disburseDate;
    private String otherAcctNo;
    private Boolean isDisburseNotificationReq;
    private String notificationChannel;
    private String repaymentChannel;
    private LocalDate repaymentStartDate;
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
    private String initiatorBranch;
    private String reviewerBranch;
    private String reviewer;
    private String relationshipOfficer;
    private String relationshipOfficerName;
    private String reviewerComment;
    private Timestamp customStartDate;
    private String customTenor;
    private LoanCustomTenorPeriod customTenorDuration;
    private boolean tranchedDisbursementEnabled;
    private InterestValueEffectiveDateEnum interestValueEffectiveDate;
    private Timestamp interestValueScheduledDate;
    private String accountUUID;
    private String customerBranch;
    private String crmsCode;
    private Timestamp valueDate;
    private Boolean isInsiderLoan;
    private BulletType bulletType;
    private String relationshipOfficerBranch;
    private InterestRateTypeEnum interestRateType;
    private BigDecimal baseInterestRate;
    private BigDecimal interestRateSpread;
    private Boolean initiateDisbursement = true;
    private Boolean isPlacement = false;
    private Integer transactionSubSource = 4;

}

package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.*;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanResponseDto {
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
    private Integer interestRate;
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
    private String initiatorBranch;
    private String reviewerBranch;
    private String reviewer;
    private String relationshipOfficer;
    private String relationshipOfficerName;
    private String reviewerComment;
    private Timestamp customStartDate;
    private LoanCustomTenorPeriod customTenor;
    private String customTenorDuration;
    private InterestValueEffectiveDateEnum interestValueEffectiveDate;
    private Timestamp interestValueScheduledDate;
    private String accountUUID;
    private String customerBranch;
    private boolean tranchedDisbursementEnabled;
    private Collection<DisbursementTranche> disbursementTranches;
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
    @Setter
    @Getter
    public static class DisbursementTranche {
        private UUID tranchId;
        private Integer percentage;
        private BigDecimal amount;
        private String scheduledDisbursementDate;
        private String createdBy;
        private UUID createdById;
        private LocalDateTime dateCreated;
        private LocalDateTime disbursedDate;
        private DisbursementStatusEnum disbursementStatus;
    }
}

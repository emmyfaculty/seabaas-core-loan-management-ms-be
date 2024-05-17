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
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class RestructuringLoanResponseDto {
    private UUID loanId;
    private BigDecimal totalOutstandingBalance;
    private String loanAccount;
    private LoanActivityState loanStatus;
    private String productName;
    private Timestamp updatedOn;
    private String reviewedBy;
    private UUID loanTypeId;
    private String loanTypeName;
    private Boolean isRecord;
    private Boolean isRequest;
    private Boolean isDraft;
    private RequestStatusEnum recordStatus;
    private String createdBy;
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
    private Collection<LoanResponseDto.DisbursementTranche> disbursementTranches;

    @Setter
    @Getter
    public static class DisbursementTranche {
        private UUID tranchId;
        private Integer percentage;
        private String scheduledDisbursementDate;
        private String createdBy;
        private UUID createdById;
        private LocalDateTime dateCreated;
        private LocalDateTime disbursedDate;
        private boolean isDisbursed;
    }
}

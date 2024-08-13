package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.InterestAccrualOptionEnum;
import com.bazaratech.seabaas.enums.InterestRateTypeEnum;
import com.bazaratech.seabaas.enums.InterestValueEffectiveDateEnum;
import com.bazaratech.seabaas.enums.LoanCustomTenorPeriod;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRequestType;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.enums.RepaymentAccountSourceEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanDto {
    @NotNull(message = "Customer name cannot be null")
    private String customerName;
    @NotNull(message = "Customer id cannot be null")
    private String customerId;
    @NotNull(message = "acctNo cannot be null")
    private String acctNo;
    @NotNull(message = "bvn cannot be null")
    private String bvn;
    private String loanPurpose;
    private String turnOverEarnPeriod;
    private String earningType;
    private LoanRequestType loanRequestType = LoanRequestType.BOOKING;
    private BigDecimal disburseAmount;
    private int earningDuration;
    private BigDecimal earnValue;
    @NotNull(message = "principal cannot be null")
    private BigDecimal principal;
    @NotNull(message = "interest rate cannot be null")
    private Integer interestRate; // interestRate = baseInterestRate + interestRateSpread
    @NotNull(message = "tenor value cannot be null")
    private Integer tenorValue;
    @NotNull(message = "tenor period cannot be null")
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
    //is disbursement notification required - determines whether or not to send notifications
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
    private List<String> email;
    private DisbursementAccountSourceEnum disbursementAccountSource;
    private InterestAccrualOptionEnum interestAccrualOption;
    @NotNull(message = "productId cannot be null")
    private UUID productId;
    @NotNull(message = "productType cannot be null")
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
    private Collection<DisbursementTranche> disbursementTranches;
    private InterestValueEffectiveDateEnum interestValueEffectiveDate;
    private Timestamp interestValueScheduledDate;
    private String accountUUID;
    private String customerBranch;
    private String crmsCode;
    private Timestamp valueDate;
    private Boolean isInsiderLoan;
    //private UUID cashInvestmentBookingId;
    private BulletType bulletType;
    private String relationshipOfficerBranch;
    private InterestRateTypeEnum interestRateType;
    private BigDecimal baseInterestRate;
    private BigDecimal interestRateSpread;
    @Schema(hidden = true)
    private Boolean initiateDisbursement = true;
    private boolean isPlacement;

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DisbursementTranche {
        private Integer tranchId;
        private Integer percentage;
        private Timestamp scheduledDisbursementDate;
    }

    public Boolean isRepaymentStartDateValid() {
        if (repaymentStartDate != null) {
            return repaymentStartDate.isAfter(LocalDate.now());
        }
        return true;
    }
}

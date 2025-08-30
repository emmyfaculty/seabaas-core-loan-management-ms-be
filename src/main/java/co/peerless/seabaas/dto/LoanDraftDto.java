package co.peerless.seabaas.dto;

import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.enums.TranchMethodEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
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
public class LoanDraftDto {
    private String customerName;
    private String customerId;
    private String acctNo;
    private String bvn;
    private String customerNumber;
    private String loanPurpose;
    private String turnOverEarnPeriod;
    private String earningType;
    private LoanRequestType loanRequestType = LoanRequestType.BOOKING;
    private BigDecimal disburseAmount;
    private int earningDuration;
    private BigDecimal earnValue;
    private BigDecimal principal;
    private BigDecimal interestRate; // interestRate = baseInterestRate + interestRateSpread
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
    private TranchMethodEnum applicableTranchMethod;
    private Collection<LoanDto.DisbursementTranche> disbursementTranches;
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
        private LoanRepaymentFrequency trancheFrequency;
        private Integer trancheTenorValue;
        private LoanTenorPeriod trancheTenorPeriod;
        private Integer customTrancheIntervalValue;
        private LoanCustomTenorPeriod customTrancheIntervalPeriod;
    }

    public Boolean isRepaymentStartDateValid() {
        if (repaymentStartDate != null) {
            return repaymentStartDate.isAfter(LocalDate.now());
        }
        return true;
    }
}

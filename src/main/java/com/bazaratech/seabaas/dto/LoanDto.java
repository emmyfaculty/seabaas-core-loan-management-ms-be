package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.DisbursementAccountSourceEnum;
import com.bazaratech.seabaas.enums.DisbursementMethodEnum;
import com.bazaratech.seabaas.enums.InterestAccrualOptionEnum;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.enums.RepaymentAccountSourceEnum;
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
public class LoanDto {
    private String customerName;
    private String customerId;
    private String acctNo;
    private String bvn;
    private String loanPurpose;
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
    private String repaymentFrequencyPeriod;
    private String repaymentFrequencyStartDate;
    private String repaymentFrequencyValue;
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
    private String customerBranch;
    private String approverBranch;
    private String approver;
    private String relationshipOfficer;
    private String approverComment;
        /*
        @JsonManagedReference
        private Collection<DisburseLoanDetailsDTO> disburseLoanDetailsCollection;
        @JsonManagedReference
        private Collection<InterestAccrualActivityDTO> interestAccrualActivityCollection;
        @JsonManagedReference
        private Collection<LoanRepaymentActivityDTO> loanRepaymentActivityCollection;
        @JsonManagedReference
        private Collection<LoanReconciliationActivityDTO> loanReconciliationActivityCollection;
        @JsonManagedReference
        private Collection<LoanRepaymentScheduleDTO> loanRepaymentScheduleCollection;
        @JsonManagedReference
        private Collection<LoanAssetDTO> loanAssetCollection;
        @JsonManagedReference
        private LoanDefaultersDTO loanDefaulters;

         */

}

package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.model.InterestAccrualActivityModel;
import com.bazaratech.seabaas.model.LoanAssetModel;
import com.bazaratech.seabaas.model.LoanRepaymentActivityModel;
import com.bazaratech.seabaas.model.ProductModel;
import com.bazaratech.seabaas.model.LoanDefaultersModel;
import com.bazaratech.seabaas.model.LoanReconciliationActivityModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.LoanActivityModel;
import lombok.Getter;
import lombok.Setter;


import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;

@Getter
@Setter
public class LoanDto {
    private UUID id;
    private String customerName;
    private UUID customerId;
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
    private Date disburseDate;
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
    private Date dateCreated;
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private Date lastModifiedDate;
    private String approvedBy;
    private UUID approvedById;
    private Date approvedDate;
    private Date deletedDate;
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
    private Collection<LoanRepaymentActivityModel> loanRepaymentActivityCollection;
    private Collection<InterestAccrualActivityModel> interestAccrualActivityCollection;
    private Collection<LoanAssetModel> loanAssetCollection;
    private ProductModel productId;
    private LoanDefaultersModel loanDefaulters;
    private Collection<LoanReconciliationActivityModel> loanReconciliationActivityCollection;
    private Collection<LoanRepaymentScheduleModel> loanRepaymentScheduleCollection;
    private Collection<DisburseLoanDetailsModel> disburseLoanDetailsCollection;
    private Collection<LoanActivityModel> loanActivityCollection;
}

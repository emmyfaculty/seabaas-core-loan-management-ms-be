package co.peerless.seabaas.interfaces;

import co.peerless.seabaas.enums.DisbursementAccountSourceEnum;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.InterestAccrualOptionEnum;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.RepaymentAccountSourceEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.TrancheRepaymentStrategy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.UUID;

public interface LoanModelInterface {
        UUID getLoanId();
        void setLoanId(UUID loanId);

        String getCustomerName();
        void setCustomerName(String customerName);

        String getCustomerId();
        void setCustomerId(String customerId);

        String getAcctNo();
        void setAcctNo(String acctNo);

        String getBvn();
        void setBvn(String bvn);

        String getTurnOverEarnPeriod();
        void setTurnOverEarnPeriod(String turnOverEarnPeriod);

        String getEarningType();
        void setEarningType(String earningType);

        Integer getEarningDuration();
        void setEarningDuration(Integer earningDuration);

        BigDecimal getEarnValue();
        void setEarnValue(BigDecimal earnValue);

        String getLoanPurpose();
        void setLoanPurpose(String loanPurpose);

        BigDecimal getPrincipal();
        void setPrincipal(BigDecimal principal);

        BigDecimal getPreviousPrincipal();
        void setPreviousPrincipal(BigDecimal previousPrincipal);

        BigDecimal getPrincipalBeforeEquity();
        void setPrincipalBeforeEquity(BigDecimal principalBeforeEquity);

        BigDecimal getDisburseAmount();
        void setDisburseAmount(BigDecimal disburseAmount);

        BigDecimal getInterestRate();
        void setInterestRate(BigDecimal interestRate);

        Integer getTenorValue();
        void setTenorValue(Integer tenorValue);

        LoanTenorPeriod getTenorPeriod();
        void setTenorPeriod(LoanTenorPeriod tenorPeriod);

        Boolean getIsMoratoriumReq();
        void setIsMoratoriumReq(Boolean isMoratoriumReq);

        Integer getMoratoriumValue();
        void setMoratoriumValue(Integer moratoriumValue);

        String getMoratoriumPeriod();
        void setMoratoriumPeriod(String moratoriumPeriod);

        MoratoriumDuration getMoratoriumDuration();
        void setMoratoriumDuration(MoratoriumDuration moratoriumDuration);

        Boolean getIsGraceReq();
        void setIsGraceReq(Boolean isGraceReq);

        Integer getGraceValue();
        void setGraceValue(Integer graceValue);

        LoanTenorPeriod getGracePeriod();
        void setGracePeriod(LoanTenorPeriod gracePeriod);

        DisbursementMethodEnum getDisburseMethod();
        void setDisburseMethod(DisbursementMethodEnum disburseMethod);

        String getDisburseAcct();
        void setDisburseAcct(String disburseAcct);

        Timestamp getDisburseDate();
        void setDisburseDate(Timestamp disburseDate);

        String getOtherAcctNo();
        void setOtherAcctNo(String otherAcctNo);

        Boolean getIsDisburseNotificationReq();
        void setIsDisburseNotificationReq(Boolean isDisburseNotificationReq);

        String getNotificationChannel();
        void setNotificationChannel(String notificationChannel);

        String getRepaymentChannel();
        void setRepaymentChannel(String repaymentChannel);

        RepaymentAccountSourceEnum getRepaymentSource();
        void setRepaymentSource(RepaymentAccountSourceEnum repaymentSource);

        String getRepaymentAcct();
        void setRepaymentAcct(String repaymentAcct);

        LoanStatus getStatus();
        void setStatus(LoanStatus status);

        String getTenantId();
        void setTenantId(String tenantId);

        String getCreatedBy();
        void setCreatedBy(String createdBy);

        UUID getCreatedById();
        void setCreatedById(UUID createdById);

        Timestamp getDateCreated();
        void setDateCreated(Timestamp dateCreated);

        UUID getLastModifiedById();
        void setLastModifiedById(UUID lastModifiedById);

        String getLastModifiedBy();
        void setLastModifiedBy(String lastModifiedBy);

        Timestamp getLastModifiedDate();
        void setLastModifiedDate(Timestamp lastModifiedDate);

        String getReviewedBy();
        void setReviewedBy(String reviewedBy);

        UUID getReviewedById();
        void setReviewedById(UUID reviewedById);

        Timestamp getReviewedDate();
        void setReviewedDate(Timestamp reviewedDate);

        Timestamp getDeletedDate();
        void setDeletedDate(Timestamp deletedDate);

        UUID getDeletedById();
        void setDeletedById(UUID deletedById);

        String getDeleteBy();
        void setDeleteBy(String deleteBy);

        RequestStatusEnum getRequestStatus();
        void setRequestStatus(RequestStatusEnum requestStatus);

        LoanRequestType getLoanRequestType();
        void setLoanRequestType(LoanRequestType loanRequestType);

        BigInteger getEquityContribution();
        void setEquityContribution(BigInteger equityContribution);

        boolean isEquityContributionRequired();
        void setEquityContributionRequired(boolean isEquityContributionRequired);

        LoanRepaymentFrequency getRepaymentFrequency();
        void setRepaymentFrequency(LoanRepaymentFrequency repaymentFrequency);

        String getRepaymentFrequencyPeriod();
        void setRepaymentFrequencyPeriod(String repaymentFrequencyPeriod);

        String getRepaymentFrequencyStartDate();
        void setRepaymentFrequencyStartDate(String repaymentFrequencyStartDate);

        String getRepaymentFrequencyValue();
        void setRepaymentFrequencyValue(String repaymentFrequencyValue);

        LoanRepaymentPattern getRepaymentPattern();
        void setRepaymentPattern(LoanRepaymentPattern repaymentPattern);

        String getDisbursementAccountLedgerId();
        void setDisbursementAccountLedgerId(String disbursementAccountLedgerId);

        String getCustomerCategory();
        void setCustomerCategory(String customerCategory);

        String getLoanAccount();
        void setLoanAccount(String loanAccount);

        String getSupportingDocument();
        void setSupportingDocument(String supportingDocument);

        String getCurrency();
        void setCurrency(String currency);

        String getChannel();
        void setChannel(String channel);

        LoanActivityState getApplicationStage();
        void setApplicationStage(LoanActivityState applicationStage);

        DisbursementAccountSourceEnum getDisbursementAccountSource();
        void setDisbursementAccountSource(DisbursementAccountSourceEnum disbursementAccountSource);

        InterestAccrualOptionEnum getInterestAccrualOption();
        void setInterestAccrualOption(InterestAccrualOptionEnum interestAccrualOption);

        UUID getProductId();
        void setProductId(UUID productId);

        UUID getProductType();
        void setProductType(UUID productType);

        String getProductCategoryName();
        void setProductCategoryName(String productCategoryName);

        String getProductTypeName();
        void setProductTypeName(String productTypeName);

        String getInitiatorBranch();
        void setInitiatorBranch(String initiatorBranch);

        String getReviewerBranch();
        void setReviewerBranch(String reviewerBranch);

        String getReviewer();
        void setReviewer(String reviewer);

        String getReviewerComment();
        void setReviewerComment(String reviewerComment);

        String getProductName();
        void setProductName(String productName);

        Boolean getIsLoanDraft();
        void setIsLoanDraft(Boolean isLoanDraft);

        Boolean getIsLoanRequest();
        void setIsLoanRequest(Boolean isLoanRequest);

        Boolean getIsLoanRecord();
        void setIsLoanRecord(Boolean isLoanRecord);

        String getRelationshipOfficer();
        void setRelationshipOfficer(String relationshipOfficer);

        String getRelationshipOfficerName();
        void setRelationshipOfficerName(String relationshipOfficerName);

        Boolean getSuperUser();
        void setSuperUser(Boolean superUser);

        Boolean getStaff();
        void setStaff(Boolean staff);

        String getDisbursed();
        void setDisbursed(String disbursed);

        Integer getCustomTenor();
        void setCustomTenor(Integer customTenor);

        LoanCustomTenorPeriod getCustomTenorDuration();
        void setCustomTenorDuration(LoanCustomTenorPeriod customTenorDuration);

        String getLoanTypeName();
        void setLoanTypeName(String loanTypeName);

        UUID getLoanTypeId();
        void setLoanTypeId(UUID loanTypeId);

        boolean isTranchedDisbursementEnabled();
        void setTranchedDisbursementEnabled(boolean isTranchedDisbursementEnabled);

        TrancheRepaymentStrategy getTrancheRepaymentStrategy();
        void setTrancheRepaymentStrategy(TrancheRepaymentStrategy trancheRepaymentStrategy);

        InterestValueEffectiveDateEnum getInterestValueEffectiveDate();
        void setInterestValueEffectiveDate(InterestValueEffectiveDateEnum interestValueEffectiveDate);

        Timestamp getInterestValueScheduledDate();
        void setInterestValueScheduledDate(Timestamp interestValueScheduledDate);

        String getChangedColumns();
        void setChangedColumns(String changedColumns);

        String getAccountId();
        void setAccountId(String accountId);

        String getLoanOriginatingStaff();
        void setLoanOriginatingStaff(String loanOriginatingStaff);

        String getLoanOriginatingBranch();
        void setLoanOriginatingBranch(String loanOriginatingBranch);

        BigDecimal getPenalInterest();
        void setPenalInterest(BigDecimal penalInterest);
}

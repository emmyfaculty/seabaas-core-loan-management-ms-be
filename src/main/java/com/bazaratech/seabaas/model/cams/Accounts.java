package com.bazaratech.seabaas.model.cams;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "Accounts")
@JsonIgnoreProperties(ignoreUnknown = true)
public class Accounts {
    private String accountId;
    private String accountNo;
    private BigDecimal clearedBalance;
    private Boolean hasOverdraft;
    private String replicatedFrom;
    private String branchCodeOfApprover;
    private String branchCodeOfInitiator;

    @Id
    @Column(name = "ACCOUNT_UUID", nullable = false)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    @Basic
    @Column(name = "ACCOUNT_NO", nullable = true)
    public String getAccountNo() {
        return accountNo;
    }

    public void setAccountNo(String accountNo) {
        this.accountNo = accountNo;
    }

    @Basic
    @Column(name = "CLEARED_BALANCE", nullable = true)
    public BigDecimal getClearedBalance() {
        return clearedBalance;
    }

    public void setClearedBalance(BigDecimal clearedBalance) {
        this.clearedBalance = clearedBalance;
    }

    @Basic
    @Column(name = "HAS_OVERDRAFT", nullable = true)
    public Boolean getHasOverdraft() {
        return hasOverdraft;
    }

    public void setHasOverdraft(Boolean hasOverdraft) {
        this.hasOverdraft = hasOverdraft;
    }

    @Basic
    @Column(name = "REPLICATED_FROM", nullable = true)
    public String getReplicatedFrom() {
        return replicatedFrom;
    }

    public void setReplicatedFrom(String replicatedFrom) {
        this.replicatedFrom = replicatedFrom;
    }

    @Basic
    @Column(name = "BRANCH_CODE_OF_APPROVER", nullable = true)
    public String getBranchCodeOfApprover() {
        return branchCodeOfApprover;
    }

    public void setBranchCodeOfApprover(String branchCodeOfApprover) {
        this.branchCodeOfApprover = branchCodeOfApprover;
    }

    @Basic
    @Column(name = "BRANCH_CODE_OF_INITIATOR", nullable = true)
    public String getBranchCodeOfInitiator() {
        return branchCodeOfInitiator;
    }

    public void setBranchCodeOfInitiator(String branchCodeOfInitiator) {
        this.branchCodeOfInitiator = branchCodeOfInitiator;
    }
}

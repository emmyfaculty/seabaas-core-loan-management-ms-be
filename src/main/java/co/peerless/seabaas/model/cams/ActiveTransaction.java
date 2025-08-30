package co.peerless.seabaas.model.cams;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "ActiveTransaction")
@JsonIgnoreProperties(ignoreUnknown = true)
public class ActiveTransaction {
    private Long accountId;
    private String accountNo;
    private LocalDate tranDate;
    private BigDecimal clearedBalanceAfterTran;
    private String transactionType;
    private BigDecimal transactionAmount;

    @Id
    @Column(name = "ACTIVE_TRANSACTION_ID", nullable = false)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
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
    @Column(name = "TRAN_DATE", nullable = true)
    public LocalDate getTranDate() {
        return tranDate;
    }

    public void setTranDate(LocalDate tranDate) {
        this.tranDate = tranDate;
    }

    @Basic
    @Column(name = "CLEARED_BALANCE_AFTER_TRAN", nullable = true)
    public BigDecimal getClearedBalanceAfterTran() {
        return clearedBalanceAfterTran;
    }

    public void setClearedBalanceAfterTran(BigDecimal clearedBalanceAfterTran) {
        this.clearedBalanceAfterTran = clearedBalanceAfterTran;
    }

    @Basic
    @Column(name = "TRANSACTION_TYPE", nullable = true)
    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    @Basic
    @Column(name = "TRANSACTION_AMOUNT", nullable = true)
    public BigDecimal getTransactionAmount() {
        return transactionAmount;
    }

    public void setTransactionAmount(BigDecimal transactionAmount) {
        this.transactionAmount = transactionAmount;
    }
}

package com.bazaratech.seabaas.model.cams;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "DailyOperatingBalances")
@JsonIgnoreProperties(ignoreUnknown = true)
public class DailyOperatingBalances {
    private Long accountId;
    private String accountNo;
    private BigDecimal closingBalance;

    @Id
    @Column(name = "DAILY_OPERATING_BALANCE_ID", nullable = false)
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
    @Column(name = "CLOSING_BALANCE", nullable = true)
    public BigDecimal getClosingBalance() {
        return closingBalance;
    }

    public void setClosingBalance(BigDecimal closingBalance) {
        this.closingBalance = closingBalance;
    }



}

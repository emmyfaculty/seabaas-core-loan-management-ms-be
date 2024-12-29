package com.bazaratech.seabaas.model.cams;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@JsonIgnoreProperties(ignoreUnknown = true)
public class Accounts {
    private Integer ACCOUNT_ID;
    private String ACCOUNT_NO;
    private BigDecimal CLEARED_BALANCE;
    private Boolean HAS_OVERDRAFT;

    @Id
    @Column(name = "ACCOUNT_ID", nullable = false)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer getACCOUNT_ID() {
        return ACCOUNT_ID;
    }

    public void setACCOUNT_ID(Integer ACCOUNT_ID) {
        this.ACCOUNT_ID = ACCOUNT_ID;
    }

    @Basic
    @Column(name = "ACCOUNT_NO", nullable = true)
    public String getACCOUNT_NO() {
        return ACCOUNT_NO;
    }

    public void setACCOUNT_NO(String ACCOUNT_NO) {
        this.ACCOUNT_NO = ACCOUNT_NO;
    }

    @Basic
    @Column(name = "CLEARED_BALANCE", nullable = true)
    public BigDecimal getCLEARED_BALANCE() {
        return CLEARED_BALANCE;
    }

    public void setCLEARED_BALANCE(BigDecimal CLEARED_BALANCE) {
        this.CLEARED_BALANCE = CLEARED_BALANCE;
    }

    @Basic
    @Column(name = "HAS_OVERDRAFT", nullable = true)
    public Boolean getHAS_OVERDRAFT() {
        return HAS_OVERDRAFT;
    }

    public void setHAS_OVERDRAFT(Boolean HAS_OVERDRAFT) {
        this.HAS_OVERDRAFT = HAS_OVERDRAFT;
    }
}

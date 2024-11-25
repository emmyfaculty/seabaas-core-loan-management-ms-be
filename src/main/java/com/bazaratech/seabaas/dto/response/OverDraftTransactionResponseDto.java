package com.bazaratech.seabaas.dto.response;

import java.util.List;

import com.bazaratech.seabaas.model.lms.OverdraftSessionModel;
import com.bazaratech.seabaas.model.lms.OverdraftTransactionModel;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class OverDraftTransactionResponseDto {
    private BigDecimal totalTransactionVolume;
    private int totalTransactionCount;
    private BigDecimal totalWithdrawals; 
    private BigDecimal totalDeposits;
    // private BigDecimal overDraftBalance;
    private List<OverdraftTransactionModel> transactions;
}




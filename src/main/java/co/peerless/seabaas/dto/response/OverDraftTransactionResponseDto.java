package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.model.lms.OverdraftTransactionModel;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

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




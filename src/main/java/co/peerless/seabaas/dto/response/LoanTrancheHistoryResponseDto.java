package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.TrancheRepaymentStrategy;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class LoanTrancheHistoryResponseDto {
    private TrancheRepaymentStrategy trancheRepaymentStrategy;
    private BigDecimal totalTranchAmount;
    private BigDecimal totalDisbursedAmount;
    private BigDecimal balanceAmount;
    private List<TrancheHistoryItem> tranches;

    @Getter
    @Setter
    public static class TrancheHistoryItem {
        private UUID id;
        private UUID requestId;
        private UUID loanId;
        private Integer tranchId;
        private DisbursementMethodEnum disburseMethod;
        private DisbursementStatusEnum disbursementStatus;
        private LoanStatus tranchStatus;
        private BigDecimal amount;
        private BigDecimal percentage;
        private BigDecimal disbursedAmount;
        private LocalDateTime scheduledDisbursementDate;
        private LocalDateTime disbursedDate;
        private String createdBy;
        private UUID createdById;
        private LocalDateTime dateCreated;
        private String lastModifiedBy;
        private UUID lastModifiedById;
        private LocalDateTime lastModifiedDate;
        private boolean disbursed;
        private boolean transactionReversed;
    }
}

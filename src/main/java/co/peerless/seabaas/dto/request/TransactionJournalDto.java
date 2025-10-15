package co.peerless.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Builder
@Data
public class TransactionJournalDto {

    private String requestId;
    private String currencyCode;
    private String initiatedBy;
    private String approvedBy;
    private String fcyCurrency;
    private int fcyAmount;
    private int lcyAmount;
    private int exchangeRate;
    private String loanContractId;
    private String initiatedByBranchCode;
    private String approvedByBranchCode;
    private String approvedDate;
    private String initiatedDate;
    private int multipleDebit;
    private String valueDate;
    private String reconciliationRemarks;
    private boolean isFuture;
    private boolean isCrossCurrency;
    private int transactionCategory;
    private int transactionSource;
    private int transactionSubSource;
    private String thirdPartySource;
    private String daoCode;
    private String channelId;
    @JsonProperty("debitEntries")
    private List<DebitEntries> debitEntries;
    @JsonProperty("creditEntries")
    private List<CreditEntries> creditEntries;


    @Data
    @Builder
    public static class DebitEntries {
        private String debitAccountNumber;
        private String debitNarration;
        private int transactionCategory;
        private int transactionSubSource;
        private BigDecimal debitAmount;


    }

    @Data
    @Builder
    public static class CreditEntries {
        private String creditAccountNumber;
        private String creditNarration;
        private int transactionCategory;
        private int transactionSubSource;
        private BigDecimal creditAmount;
    }
}




package com.bazaratech.seabaas.dto.request;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class CustomerJournalDto {

    private String requestId;
    private String currencyCode;
    private String initiatedBy;
    private String approvedBy;
    private String postedBy;
    private String initiatedByBranchCode;
    private String approvedByBranchCode;
    private String postedByBranchCode;
    private LocalDateTime approvedDate;
    private LocalDateTime initiatedDate;
    private LocalDateTime postedDate;
    private int multipleDebit;
    private LocalDateTime valueDate;
    private String reconciliationRemarks;
    private boolean isFuture;
    private int transactionCategory;
    private int transactionSource;
    private int transactionSubSource;
    private String thirdPartySource;
    private DebitEntries debitEntries;
    private CreditEntries creditEntries;

    @Data
    @Builder
    public static class CreditEntries {
        private String creditAccountNumber;
        private String creditNarration;
        private BigDecimal creditAmount;
    }

    @Data
    @Builder
    public static class DebitEntries {

        private String debitAccountNumber;
        private String debitNarration;
        private BigDecimal debitAmount;
    }
}

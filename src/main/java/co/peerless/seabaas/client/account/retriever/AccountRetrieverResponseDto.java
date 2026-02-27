package co.peerless.seabaas.client.account.retriever;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountRetrieverResponseDto {

    private BigDecimal totalBalance;
    private AccountValue value;
    private String requestId;
    private String errorMessage;
    private String message;
    private String hasError;
    private String responseCode;
    private String responseDescription;
    private String isSuccess;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AccountValue {

        private int accountId;
        private String accountUUID;
        private String accountName;
        private String accountType;
        private int accountCategory;
        private BigDecimal unClearedBalance;
        private BigDecimal clearedBalance;
        private BigDecimal availableBalance;
        private BigDecimal overDraftLimit;
        private BigDecimal lienAmount;
        private BigDecimal minBalance;
        private BigDecimal maxBalance;
        private BigDecimal maxDailyCredit;
        private BigDecimal maxDailyDebit;
        private BigDecimal maxOneTimeDebit;
        private String freezeCode;
        private String approvedBy;
        private String productId;
        private String customerId;
        private String parentLedgerId;
        private String parentLedgerCode;
        private Boolean isJointAccount;
        private String accountGroup;
        private String bvn;
        private String parentLedgerName;
        private String currencyCode;
        private String branchCode;
    }
}

package co.peerless.seabaas.client.account.balances;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class OpeningAndClosingBalanceDto {
    private BigDecimal totalBalance;
    private AccountValue value;


    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public class AccountValue {
        private String accountNo;
        private String accountName;
        private BigDecimal availableBalance;
        private List<AccountBalances> balances;
        private String requestId;
        private String errorMessage;
        private String message;
        private String hasError;
        private String responseCode;
        private String responseDescription;
    }

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public class AccountBalances {
        private BigDecimal closingBalance;
        private BigDecimal openingBalance;
        private String date;
    }

}
package co.peerless.seabaas.client.account.management;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AccountClosureResponseDto {
    private Value value;
    private String requestId;
    private String responseCode;
    private String errorMessage;
    private boolean hasError;
    private String responseDescription;
    private String requestTime;
    private String responseTime;
    private boolean isSuccess;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Value {
        private String accountStatus;
        private String accountNo;

    }
}

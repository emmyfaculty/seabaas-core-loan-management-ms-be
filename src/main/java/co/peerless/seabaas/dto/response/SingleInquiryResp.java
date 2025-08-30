package co.peerless.seabaas.dto.response;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class SingleInquiryResp {

    @JsonProperty("value")
    @JsonAlias("Value")
    private List<Value> value;

    @JsonProperty("requestId")
    @JsonAlias("RequestId")
    private String requestId;

    @JsonProperty("ErrorMessage")
    @JsonAlias("errorMessage")
    private String errorMessage;

    @JsonProperty("errors")
    @JsonAlias("Errors")
    private Map<String, Object> errors;

    @JsonProperty("hasError")
    @JsonAlias("HasError")
    private boolean hasError;

    @JsonProperty("responseCode")
    @JsonAlias("ResponseCode")
    private String responseCode;

    @JsonProperty("responseDescription")
    @JsonAlias("ResponseDescription")
    private String responseDescription;

    @JsonProperty("requestTime")
    @JsonAlias("RequestTime")
    private String requestTime;

    @JsonProperty("responseTime")
    @JsonAlias("ResponseTime")
    private String responseTime;

    @JsonProperty("activityTime")
    @JsonAlias("ActivityTime")
    private double activityTime;

    @JsonProperty("isSuccess")
    @JsonAlias("IsSuccess")
    private boolean isSuccess;


    @Data
    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Value {
        @JsonProperty("requestId")
        @JsonAlias("RequestId")
        private String requestId;

        @JsonProperty("transactionIndex")
        @JsonAlias("transactionIndex")
        private String transactionIndex;

        @JsonProperty("transactionAmount")
        @JsonAlias("transactionAmount")
        private String transactionAmount;

        @JsonProperty("transactionId")
        @JsonAlias("TransactionId")
        private String transactionId;

        @JsonProperty("narration")
        @JsonAlias("Narration")
        private String narration;

        @JsonProperty("isPosted")
        @JsonAlias("IsPosted")
        private boolean isPosted;
    }

    @Getter @Setter
    public static class Errors {

    }
}
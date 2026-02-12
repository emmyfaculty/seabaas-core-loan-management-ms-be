package co.peerless.seabaas.client.fiscalperiod;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CurrentFiscalPeriodResponseDto {
    private boolean success;
    private CurrentFiscalPeriodData data;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CurrentFiscalPeriodData {
        private String id;
        private String period_code;
        private String start_date;
        private String end_date;

        @JsonProperty("period_code")
        private String fiscal_period_code;
    }
}

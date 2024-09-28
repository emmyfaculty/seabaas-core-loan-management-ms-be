package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.dto.ChargeValue;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeResponseBodyDto {

    @JsonProperty("data")
    private ResponseData data;

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ResponseData {
        private String charge_id;
        private String name;
        private UUID currency_id;
        private String currency;
        @JsonProperty("charge_value")
        private Collection<ChargeValue> charge_value;
        @JsonProperty("charge_impacted_ledgers")
        private List<ChargeImpactedLedger> charge_impacted_ledgers;
        @JsonProperty("charge_applicable_tax")
        private List<ApplicableTaxCharge> charge_applicable_taxes;


        @Setter
        @Getter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class ChargeImpactedLedger {

            private String charge_impacted_ledger_id;
            private String gl_class;
            private String ledger_id;
            private String ledger_name;
            private String ledger_code;
        }

        @Setter
        @Getter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class ApplicableTaxCharge {

            private String charge_applicable_tax_id;
            private String tax_id;
            private String tax_name;
            private String ledger_name;
            private String ledger_code;
        }
    }
}

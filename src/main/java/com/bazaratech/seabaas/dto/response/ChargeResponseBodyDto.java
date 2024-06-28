package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.ChargeType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import java.util.Collection;
import java.util.List;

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
        private String name;
        private String currency;
        @JsonProperty("charge_value")
        private Collection<ChargeValue> charge_value;
        @JsonProperty("charge_impacted_ledgers")
        private List<ChargeImpactedLedger> charge_impacted_ledgers;
        @JsonProperty("charge_applicable_tax")
        private List<ApplicableTaxCharge> charge_applicable_taxes;

        @Getter
        @Setter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class ChargeValue {

            private String charge_value_id;
            private String charge_type;
            private String charge_amount;
            private boolean charge_interval;
            private String charge_interval_value;
            private ChargeType charge_amount_type;
            private String compare_charge_parameter;
            private String minimum_transaction_value;
            private String maximum_transaction_value;
            private String compare_charge_percentage_value;
            private String compare_charge_currency_value;
            private String charge_id;
        }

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

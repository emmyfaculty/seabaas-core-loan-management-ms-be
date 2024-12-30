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
public class TaxResponseBodyDto {

    @JsonProperty("data")
    private TaxData data;

    @Getter
    @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TaxData {

        private String name;
        private String currency;
        @JsonProperty("tax_values")
        private Collection<TaxValue> tax_values;
        @JsonProperty("tax_impacted_ledgers")
        private List<TaxImpactedLedger> tax_impacted_ledgers;

        @Getter
        @Setter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class TaxValue {

            private String tax_value_id;
            private String tax_type;
            private String tax_amount;
            private boolean tax_interval;
            private String tax_interval_value;
            private ChargeType tax_amount_type;
            private String compare_tax_parameter;
            private String minimum_transaction_value;
            private String maximum_transaction_value;
            private String compare_tax_percentage_value;
            private String compare_tax_currency_value;
        }

        @Setter
        @Getter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class TaxImpactedLedger {

            private String tax_impacted_ledger_id;
            private String gl_class;
            private String ledger_id;
            private String ledger_name;
            private String ledger_code;
        }
    }
}

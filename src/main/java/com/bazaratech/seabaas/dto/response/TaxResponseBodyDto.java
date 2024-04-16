package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.ApplicableAmountType;
import com.bazaratech.seabaas.enums.ChargeComparisonParameter;
import com.bazaratech.seabaas.enums.TaxType;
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

        private String name;
        private String currency;
        @JsonProperty("tax_values")
        private Collection<TaxValue> tax_values;
        @JsonProperty("tax_impacted_ledgers")
        private List<TaxImpactedLedgers> tax_impacted_ledgers;
        @JsonProperty("charge_applicable_tax")
        private List<ApplicableTaxCharge> charge_applicable_taxes;

        @Getter
        @Setter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class TaxValue {

            private String tax_value_id;
            private TaxType tax_type;
            private String tax_amount;
            private boolean tax_interval;
            private String tax_interval_value;
            private ApplicableAmountType applicableAmountType;
            private ChargeComparisonParameter chargeComparisonParameter;
            private String minimum_transaction_value;
            private String maximum_transaction_value;
            private String compare_tax_percentage_value;
            private String compare_tax_currency_value;
            private String charge_id;
        }

        @Setter
        @Getter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class TaxImpactedLedgers {

            private String tax_impacted_ledger_id;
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

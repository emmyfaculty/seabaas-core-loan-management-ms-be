package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.dto.ChargeValue;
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

        @JsonProperty("charge_id")
        private String chargeId;

        private String name;

        @JsonProperty("currency_id")
        private UUID currencyId;

        private String currency;

        @JsonProperty("charge_value")
        private Collection<ChargeValue> chargeValue;

        @JsonProperty("charge_impacted_ledgers")
        private List<ChargeImpactedLedger> chargeImpactedLedgers;

        @JsonProperty("charge_applicable_tax")
        private List<ChargeApplicableTaxWrapper> chargeApplicableTax;

        @Setter
        @Getter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class ChargeImpactedLedger {

            @JsonProperty("charge_impacted_ledger_id")
            private String chargeImpactedLedgerId;

            @JsonProperty("ledger_id")
            private String ledgerId;

            @JsonProperty("ledger_name")
            private String ledgerName;

            @JsonProperty("ledger_code")
            private String ledgerCode;

            @JsonProperty("gl_class")
            private String glClass;

            @JsonProperty("balance_impact")
            private String balanceImpact;

            @JsonProperty("allocation")
            private Integer allocation;

            @JsonProperty("created_by")
            private String createdBy;

            @JsonProperty("created_by_id")
            private String createdById;

            @JsonProperty("created_at")
            private String createdAt;

            @JsonProperty("last_modified_by")
            private String lastModifiedBy;

            @JsonProperty("last_modified_by_id")
            private String lastModifiedById;

            @JsonProperty("updated_at")
            private String updatedAt;

            @JsonProperty("charge_id")
            private String chargeId;
        }


        @Setter
        @Getter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class ChargeApplicableTaxWrapper {

            @JsonProperty("charge_applicable_tax_id")
            private String chargeApplicableTaxId;

            @JsonProperty("charge_applicable_taxes")
            private List<ApplicableTaxCharge> chargeApplicableTaxes;
        }

        @Setter
        @Getter
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class ApplicableTaxCharge {

            @JsonProperty("tax_id")
            private String taxId;

            @JsonProperty("tax_name")
            private String taxName;

            @JsonProperty("ledger_name")
            private String ledgerName;

            @JsonProperty("ledger_code")
            private String ledgerCode;

            @JsonProperty("currency_id")
            private String currencyId;

            private String currency;
        }
    }
}

package com.bazaratech.seabaas.dto.request;

import com.bazaratech.seabaas.dto.ChargeValue;
import com.bazaratech.seabaas.enums.AccountEventEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeRequestDto {

    @NotNull(message = "Charge name cannot be null")
    @JsonProperty("name")
    private String name;

    @JsonProperty("description")
    private String description;
    @NotNull(message = "Currency cannot be null")
    @JsonProperty("currency")
    private String currency;

    @NotNull(message = "Currency Id cannot be null")
    @JsonProperty("currency_id")
    private UUID currencyId;

    @NotNull(message = "Accounting Event type cannot be null")
    @JsonProperty("accounting_event")
    private AccountEventEnum accountingEventType;

    @NotNull(message = "Charge value cannot be null")
    @JsonProperty("charge_value")
    private List<ChargeValue> chargeValue;

    @JsonProperty("charge_applicable_tax_array")
    private List<ChargeApplicableTaxDto> chargeApplicableTaxArray;

    @NotNull(message = "Impacted Ledgers cannot be null")
    @JsonProperty("charge_impacted_ledger_array")
    private List<ImpactedLedgerDto> impactedLedgers;
}

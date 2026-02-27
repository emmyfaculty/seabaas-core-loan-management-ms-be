package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.dto.ChargeValue;
import co.peerless.seabaas.enums.AccountEventEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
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

    @JsonProperty("accounting_event")
    private AccountEventEnum accountingEventType;

    @NotNull(message = "Charge value cannot be null")
    @JsonProperty("charge_value")
    @Valid
    private List<ChargeValue> chargeValue;

    @JsonProperty("charge_applicable_tax")
    private List<ChargeApplicableTaxWrapperDto> chargeApplicableTaxArray;

    @NotNull(message = "Impacted Ledgers cannot be null")
    @JsonProperty("charge_impacted_ledgers")
    @Valid
    private List<ImpactedLedgerDto> impactedLedgers;
}

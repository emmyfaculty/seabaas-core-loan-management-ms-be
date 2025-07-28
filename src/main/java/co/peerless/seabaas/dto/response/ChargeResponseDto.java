package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.dto.ChargeValue;
import co.peerless.seabaas.dto.request.ChargeApplicableTaxDto;
import co.peerless.seabaas.dto.request.ImpactedLedgerDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeResponseDto {

    @JsonProperty("charge_id")
    private UUID chargeId;
    @JsonProperty("name")
    private String name;

    @JsonProperty("description")
    private String description;
    @JsonProperty("currency")
    private String currency;

    @JsonProperty("currency_id")
    private UUID currencyId;

    @JsonProperty("accounting_event")
    private AccountEventEnum accountingEventType;

    @JsonProperty("charge_value")
    private Collection<ChargeValue> charge_value;

    @JsonProperty("charge_applicable_tax_array")
    private List<ChargeApplicableTaxDto> chargeApplicableTaxArray;

    @JsonProperty("charge_impacted_ledger_array")
    private List<ImpactedLedgerDto> impactedLedgers;
}

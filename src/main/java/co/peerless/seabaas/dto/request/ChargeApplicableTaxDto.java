package co.peerless.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeApplicableTaxDto {

    @NotNull(message = "Tax Id cannot be null")
    @JsonProperty("tax_id")
    private UUID taxId;

    @NotNull(message = "Tax name cannot be null")
    @JsonProperty("tax_name")
    private String taxName;

    @JsonProperty("currency")
    private String currency;

    @JsonProperty("currency_id")
    private UUID currencyId;
}
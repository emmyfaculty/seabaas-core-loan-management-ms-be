package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.util.UUID;

@Setter
@Getter
public class ChargeApplicableTaxDto {

    @NotNull(message = "Tax Id cannot be null")
    @JsonProperty("tax_id")
    private UUID taxId;

    @NotNull(message = "Tax name cannot be null")
    @JsonProperty("tax_name")
    private String taxName;
}
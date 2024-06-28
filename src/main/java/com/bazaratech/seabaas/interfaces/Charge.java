package com.bazaratech.seabaas.interfaces;

import com.bazaratech.seabaas.dto.CompareChargeValue;
import com.bazaratech.seabaas.dto.FixedChargeValue;
import com.bazaratech.seabaas.dto.VariableChargeValue;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = CompareChargeValue.class, name = "Compare Charge"),
        @JsonSubTypes.Type(value = FixedChargeValue.class, name = "Fixed Charge"),
        @JsonSubTypes.Type(value = VariableChargeValue.class, name = "Variable Charge")
})

@Data
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public abstract class Charge {
    @JsonProperty("type")
    private String type;
}

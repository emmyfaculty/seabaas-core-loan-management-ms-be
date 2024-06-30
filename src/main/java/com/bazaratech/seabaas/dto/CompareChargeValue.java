package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.CompareChargeParameterType;
import com.bazaratech.seabaas.interfaces.Charge;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;

@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CompareChargeValue extends Charge {

    @JsonProperty("charge_type_array")
    private List<ChargeTypeArray> charge_type_array;

    public CompareChargeValue(String chargeCalcFormulaType) {
        super(chargeCalcFormulaType);
    }

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ChargeTypeArray{

        private CompareChargeParameterType compare_charge_parameter;
        private Integer compare_charge_percentage_value;
        private Integer compare_charge_currency_value;
    }
}
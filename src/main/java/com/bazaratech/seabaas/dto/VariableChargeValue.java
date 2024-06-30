package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.ChargeType;
import com.bazaratech.seabaas.interfaces.Charge;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;

@Setter
@Getter
public class VariableChargeValue extends Charge {

    @JsonProperty("charge_type_array")
    private List<ChargeTypeArray> charge_type_array;

    public VariableChargeValue(String chargeCalcFormulaType) {
        super(chargeCalcFormulaType);
    }

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ChargeTypeArray{

        private Integer minimum_transaction_value;
        private Integer maximum_transaction_value;
        private Integer charge_amount;
        private ChargeType charge_amount_type;
        private Boolean charge_interval;
        private Integer charge_interval_value;
    }
}
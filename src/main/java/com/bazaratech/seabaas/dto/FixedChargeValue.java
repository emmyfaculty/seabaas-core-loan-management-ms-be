package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.ChargeType;
import com.bazaratech.seabaas.interfaces.Charge;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import java.util.List;

@Setter
@Getter
public class FixedChargeValue extends Charge {

    @JsonProperty("charge_type_array")
    private List<ChargeTypeArray> charge_type_array;

    public FixedChargeValue(String chargeCalcFormulaType) {
        super(chargeCalcFormulaType);
    }

    @Setter
    @Getter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ChargeTypeArray{

        private Integer charge_amount;
        private Boolean charge_interval;
        private Integer charge_interval_value;
        private ChargeType charge_amount_type;
    }
}

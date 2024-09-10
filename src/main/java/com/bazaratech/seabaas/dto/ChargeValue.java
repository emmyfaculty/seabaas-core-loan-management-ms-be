package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.ChargeType;
import com.bazaratech.seabaas.util.BigDecimalDeserializer;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeValue {

    private String charge_type;
    @JsonDeserialize(using = BigDecimalDeserializer.class)
    private BigDecimal charge_amount;
    private boolean charge_interval;
    @JsonDeserialize(using = BigDecimalDeserializer.class)
    private BigDecimal charge_interval_value;
    private ChargeType charge_amount_type;
    private String compare_charge_parameter;
    @JsonDeserialize(using = BigDecimalDeserializer.class)
    private BigDecimal minimum_transaction_value;
    @JsonDeserialize(using = BigDecimalDeserializer.class)
    private BigDecimal maximum_transaction_value;
    @JsonDeserialize(using = BigDecimalDeserializer.class)
    private BigDecimal compare_charge_percentage_value;
    @JsonDeserialize(using = BigDecimalDeserializer.class)
    private BigDecimal compare_charge_currency_value;
}
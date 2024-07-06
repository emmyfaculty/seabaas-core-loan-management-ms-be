package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.enums.ChargeType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChargeValue {

    private String charge_type;
    private BigDecimal charge_amount;
    private boolean charge_interval;
    private BigDecimal charge_interval_value;
    private ChargeType charge_amount_type;
    private String compare_charge_parameter;
    private BigDecimal minimum_transaction_value;
    private BigDecimal maximum_transaction_value;
    private BigDecimal compare_charge_percentage_value;
    private BigDecimal compare_charge_currency_value;
}
package com.bazaratech.seabaas.enums;

public enum ChargeType {

    FIXED_CHARGE("Fixed Charge"),
    VARIABLE_CHARGE("Variable Charge"),
    COMPARABLE_CHARGE("Compare Charge");

    private final String tax_type;
    ChargeType(String tax_type) {
        this.tax_type = tax_type;
    }
}

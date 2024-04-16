package com.bazaratech.seabaas.enums;

public enum TaxType {
    
    FIXED_TAX("Fixed Tax"),
    VARIABLE_TAX("Variable Tax"),
    COMPARE_TAX("Compare Tax");

    private final String tax_type;
    TaxType(String tax_type) {
        this.tax_type = tax_type;
    }
}

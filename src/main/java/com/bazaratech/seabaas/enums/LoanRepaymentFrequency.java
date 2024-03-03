package com.bazaratech.seabaas.enums;

public enum LoanRepaymentFrequency {
    DAILY("daily"),
    WEEKLY("weekly"),
    MONTHLY("monyhly"),
    QUARTERLY("quarterly"),
    BI_ANNUALLY("bi-annually"),
    ANNUALLY("annually"),;

    private final String value;
    LoanRepaymentFrequency(String value) {
        this.value = value;
    }
}

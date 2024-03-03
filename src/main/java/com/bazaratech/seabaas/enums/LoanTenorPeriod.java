package com.bazaratech.seabaas.enums;

public enum LoanTenorPeriod {
    HOURS("hours"),
    DAYS("days"),
    WEEKS("weeks"),
    MONTHS("months"),
    YEARS("years"),;

    private final String value;
    LoanTenorPeriod(String value) {
        this.value = value;
    }
}

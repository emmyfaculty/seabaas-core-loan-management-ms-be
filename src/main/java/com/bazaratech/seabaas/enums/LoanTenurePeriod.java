package com.bazaratech.seabaas.enums;

public enum LoanTenurePeriod {
    DAYS(1),
    WEEKS(2),
    MONTHS(3),
    YEARS(4);

    private final int value;

    LoanTenurePeriod(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}


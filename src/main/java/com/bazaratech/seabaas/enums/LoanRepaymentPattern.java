package com.bazaratech.seabaas.enums;

public enum LoanRepaymentPattern {
    REDUCING_BALANCE("Reducing Balance"),
    FIXED("Fixed"),
    BULLET("Bullet");

    private final String value;
    LoanRepaymentPattern(String value) {
        this.value = value;
    }
}

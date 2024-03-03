package com.bazaratech.seabaas.enums;

public enum LoanRepaymentStatus {
    NOT_DUE("not due"),
    DUE("due"),
    LATE("late"),
    PAID("paid"),
    PARTIALLY_PAID("partially paid"),;

    private final String value;
    LoanRepaymentStatus(String value) {
        this.value = value;
    }
}

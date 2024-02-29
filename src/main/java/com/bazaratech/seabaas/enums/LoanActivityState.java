package com.bazaratech.seabaas.enums;

public enum LoanActivityState {
    INITIATION("Initiation"),
    APPROVAL("Approval"),
    REJECTION("Rejection"),
    UPDATES("Updates");

    private final String value;
    LoanActivityState(String value) {
        this.value = value;
    }
}

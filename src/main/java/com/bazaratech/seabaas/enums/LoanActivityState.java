package com.bazaratech.seabaas.enums;

public enum LoanActivityState {
    INITIATION("Initiation"),
    APPROVAL("Approval"),
    REJECTION("Rejection"),
    DELETION("Delete"),
    UPDATES("Updates"),
    RETRIEVE("Retrieve");

    private final String value;
    LoanActivityState(String value) {
        this.value = value;
    }
}

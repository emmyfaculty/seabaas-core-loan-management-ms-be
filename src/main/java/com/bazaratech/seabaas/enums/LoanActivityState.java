package com.bazaratech.seabaas.enums;

public enum LoanActivityState {
    INITIATION,
    APPROVAL,
    REJECTION,
    DELETION,
    UPDATES,
    RETRIEVE, DRAFT;


    @Override
    public String toString() {
        switch(this) {
            case INITIATION: return "Initiation";
            case APPROVAL: return "Approval";
            case REJECTION: return "Rejection";
            case DELETION: return "Delete";
            case UPDATES: return "Updates";
            case RETRIEVE: return "Retrieve";
            case DRAFT: return "Draft";
            default: throw new IllegalArgumentException();
        }
    }
}

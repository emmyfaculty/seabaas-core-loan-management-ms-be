package com.bazaratech.seabaas.enums;

public enum AccountingEntryEvent {
    DISBURSEMENT(0),
    PRINCIPAL_REPAYMENT(1),
    INTEREST_ACCRUAL(2),
    INTEREST_REPAYMENT(3),
    PENALTY_ACCRUAL(4),
    PENALTY_REPAYMENT(5),
    OVERDRAFT_USAGE(6),
    OVERDRAFT_MAPPING(7),
    RESTRUCTURING(8),
    ALL(9);

    private final int value;

    AccountingEntryEvent(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}


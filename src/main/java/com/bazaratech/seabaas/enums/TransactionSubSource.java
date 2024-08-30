package com.bazaratech.seabaas.enums;

public enum TransactionSubSource {
    FX_PLACEMENTS(70), WITHIN_BANK_TRANSFER(4);

    private final int value;

    TransactionSubSource(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}

package com.bazaratech.seabaas.enums;

public enum ActivityStatus {
    DRAFT(0),
    INREVIEW(1),
    INISSUE(2),
    APPROVED(4),
    WITHDRAWN(5),
    REJECTED(6),
    DELETE(7);

    private final int value;

    ActivityStatus(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}

package co.peerless.seabaas.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum TrancheRepaymentStrategy {
    AFTER_FIRST_TRANCHE,
    AFTER_FULL_DISBURSEMENT;

    @JsonCreator
    public static TrancheRepaymentStrategy fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return valueOf(value);
    }
}
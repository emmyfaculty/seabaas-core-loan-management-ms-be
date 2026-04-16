package co.peerless.seabaas.enums;

public enum PartialLiquidationAllocationType {
    DEFAULT_ORDERED,          // existing behavior: penalty -> interest -> principal
    PRINCIPAL_OUTSTANDING_ONLY,
    INTEREST_OUTSTANDING_ONLY
}

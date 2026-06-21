package co.peerless.seabaas.enums;

public enum RepaymentStartDateBehavior {
    DEFAULT,     // stub periods at start/end when repaymentStartDate misaligns with tenor
    SHORTENED,   // all payments land on the repaymentDate day; loan ends before tenor maturity
    LENGTHENED   // all payments land on the repaymentDate day; loan extends beyond tenor maturity
}

package com.bazaratech.seabaas.enums;

public enum LoanRepaymentStatus {
    NOT_DUE, DUE, LATE, PAID, PARTIALLY_PAID;

    // @Override
    // public String toString() {
    //     switch(this) {
    //         case NOT_DUE: return "Not Due";
    //         case DUE: return "Due";
    //         case LATE: return "Late";
    //         case PAID: return "Paid";
    //         case PARTIALLY_PAID: return "Partially Paid";
    //         default: throw new IllegalArgumentException();
    //     }
    // }
}
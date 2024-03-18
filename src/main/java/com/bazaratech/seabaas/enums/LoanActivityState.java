package com.bazaratech.seabaas.enums;

public enum LoanActivityState {
    INITIATED,
    PERFORMING, //APPROVED, Active loans
    REJECTED, //IN_ISSUE, // Rejected
    DELETED,
    UPDATED,
    RETRIEVE,
    DRAFT,
    PENDING,
    CLOSED,
    NON_PERFORMING; //Overdue loans
}

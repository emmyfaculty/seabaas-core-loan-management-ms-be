package com.bazaratech.seabaas.enums;

public enum LoanActivityState {
    APPROVED,//APPROVED, Active loans
    INITIATED,
    REJECTED, //IN_ISSUE, // Rejected
    DELETED,
    UPDATED,
    RETRIEVE,
    DRAFT,
    PENDING,
    CLOSED,
    NON_PERFORMING,
    PERFORMING,
    CANCELLED; //Overdue loans
}

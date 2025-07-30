package co.peerless.seabaas.util;

public class Constants {

    public static final int TRANSACTION_CATEGORY = 0; // means BankInduced
    public static final int TRANSACTION_CATEGORY_SYSTEM = 2; // means SystemInduced
    public static final int TRANSACTION_SOURCE = 2; // means ThirdParty
    public static final int TRANSACTION_SUBSOURCE = 4; // means WithinBankTransfer
    public static final String VARIABLE_CHARGE_TYPE = "variable charge";
    public static final String FIXED_CHARGE_TYPE = "fixed charge";
    public static final String COMPARE_CHARGE_TYPE = "compare charge";
    public static final String SYSTEM_NAME = "Loan Management System";
    public static final String SMALLEST_OF_COMPARE_PARAMETER = "smallest of";
    public static final String LARGEST_OF_COMPARE_PARAMETER = "largest of";
    public static final String TRANSACTION_TYPE_CREDIT = "CR";
    public static final String TRANSACTION_TYPE_DEBIT = "DR";
    public static final String LIEN_BRANCH_CODE = "SBN HQ";

    public static final String FIXED_TAX_TYPE = "fixed tax";
    public static final String VARIABLE_TAX_TYPE = "variable tax";
    public static final String COMPARE_TAX_TYPE = "compare tax";
    public static final String RANGE_EQUITY_CONTRIBUTION = "range";
    public static final String FIXED_EQUITY_CONTRIBUTION = "fixed";
    public static final String FIXED_EARNING_TYPE = "fixed";
    public static final String PERCENT_EARNING_TYPE = "percent";
    public static final String MODULE_NAME = "credit-mgt";

    public static final String LM_DUPLICATE_PREVENTION_CACHE_NAME = "LM_DUPLICATE_PREVENTION_CACHE";
    public static final String AUTHORIZATION_HEADER_TEXT = "Authorization";

    public static final String EOD_CUSTOMER_LOAN_ACCRUALS = "Customer Loan Accruals";
    public static final String EOD_LOAN_REPAYMENTS = "Loan repayments";
    public static final String LOAN_DISBURSEMENT = "Loan Disbursement";
    public static final String EOD_OVERDRAFT_ACCRUALS = "Overdraft Interest Accruals Processing";
    public static final String EOD_OVERDRAFT_CAPITALIZATION = "Overdraft Capitalization Processing";
    public static final String EOD_LOAN_REPAYMENTS_REMINDERS = "Send Email Reminders for Loan Repayments";

    public static final String POSTED_TAX_AMOUNT = "tax";
    public static final String POSTED_CHARGE_AMOUNT = "charge";
    public static final String INTEREST_REPAYMENT = "Interest Repayment";
    public static final String PRINCIPAL_REPAYMENT = "Principal Repayment";

    public static final String CUSTODIAL_ACCOUNTS = "CustodialAccount";

    public static final Integer[] CURRENT_ACCOUNT_CATEGORIES = {2, 3, 7, 8, 10, 12, 17, 19, 20, 27, 29, 30, 33};
    public static final String OVERDRAFT_USAGE_EVENT = "Overdraft Usage";

    public static final String EOC_KAFKA_TOPIC = "eoc-activity-status";

}

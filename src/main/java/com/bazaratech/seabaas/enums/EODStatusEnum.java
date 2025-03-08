package com.bazaratech.seabaas.enums;

public enum EODStatusEnum {
    Successful("Successful"),
    Failed("Failed"),
    //Especially for accruals not processed due to insufficient balance should be treated as successful
    Not_Processed("Not_processed");

    private final String returnedStatus;

    // Constructor to initialize the string value
    EODStatusEnum(String returnedStatus) {
        this.returnedStatus = returnedStatus;
    }

    public String getReturnedStatus() {
        return returnedStatus;
    }
}

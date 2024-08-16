package com.bazaratech.seabaas.exceptions;

public class LoanAccrualException extends RuntimeException {
    public LoanAccrualException(String message) {
        super(message);
    }

    protected LoanAccrualException(String message, Throwable cause) {
        super(message, cause);
    }
}

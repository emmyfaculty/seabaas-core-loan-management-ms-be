package com.bazaratech.seabaas.exceptions;

import org.springframework.http.HttpStatus;

public class LoanRepaymentException extends RuntimeException {
    public LoanRepaymentException(String message) {
        super(message);
    }

    protected LoanRepaymentException(String message, Throwable cause) {
        super(message, cause);
    }
}

package com.bazaratech.seabaas.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class LoanLiquidationException extends RuntimeException {
    private final HttpStatus httpStatus;

    public LoanLiquidationException(String message, HttpStatus status) {
        super(message);
        this.httpStatus = status;
    }
}

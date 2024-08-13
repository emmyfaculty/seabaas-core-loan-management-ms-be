package com.bazaratech.seabaas.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class LoanWriteOffException extends RuntimeException {
    private final HttpStatus httpStatus;

    public LoanWriteOffException(String message, HttpStatus status) {
        super(message);
        this.httpStatus = status;
    }
}

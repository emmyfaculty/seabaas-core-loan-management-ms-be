package com.bazaratech.seabaas.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class LoanRestructuringException extends RuntimeException {
    private final HttpStatus httpStatus;

    public LoanRestructuringException(String message, HttpStatus status) {
        super(message);
        this.httpStatus = status;
    }

    public LoanRestructuringException(String message,  HttpStatus httpStatus, Throwable cause) {
        super(message, cause);
        this.httpStatus = httpStatus;
    }
}

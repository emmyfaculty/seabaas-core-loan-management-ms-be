package com.bazaratech.seabaas.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class LoanModificationException extends RuntimeException {
    private final HttpStatus httpStatus;

    public LoanModificationException(String message, HttpStatus status) {
        super(message);
        this.httpStatus = status;
    }
}

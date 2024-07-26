package com.bazaratech.seabaas.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class AccountOperationException extends RuntimeException {
    private final HttpStatus httpStatus;

    public AccountOperationException(String message, HttpStatus status) {
        super(message);
        this.httpStatus = status;
    }
}

package com.bazaratech.seabaas.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class UnAuthorizedAccess extends RuntimeException {
    public UnAuthorizedAccess(String message) {
        super(message);
    }
}

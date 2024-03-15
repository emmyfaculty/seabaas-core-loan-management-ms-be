package com.bazaratech.seabaas.exceptions;

public class UnAuthorizedAccess extends RuntimeException {
    public UnAuthorizedAccess(String message) {
        super(message);
    }
}

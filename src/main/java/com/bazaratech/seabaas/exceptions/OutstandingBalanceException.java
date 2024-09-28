package com.bazaratech.seabaas.exceptions;

public class OutstandingBalanceException extends RuntimeException {
    public OutstandingBalanceException(String message) {
        super(message);
    }
}
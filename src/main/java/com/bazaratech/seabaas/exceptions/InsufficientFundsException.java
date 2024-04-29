package com.bazaratech.seabaas.exceptions;

public class InsufficientFundsException extends RuntimeException{
    public InsufficientFundsException(String msg) {
        super(msg);
    }
}

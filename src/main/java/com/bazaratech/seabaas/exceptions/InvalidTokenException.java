package com.bazaratech.seabaas.exceptions;

import com.fasterxml.jackson.core.JsonProcessingException;

public class InvalidTokenException extends RuntimeException {
    public InvalidTokenException(String message) throws JsonProcessingException {
        super(message);
    }
}

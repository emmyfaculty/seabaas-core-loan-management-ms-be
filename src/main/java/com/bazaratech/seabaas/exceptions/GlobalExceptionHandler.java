package com.bazaratech.seabaas.exceptions;

import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.PrintWriter;
import java.io.StringWriter;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(InternalErrorException.class)
    public ResponseEntity<String> handleException(Exception e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(e.getLocalizedMessage());
    }

    @ExceptionHandler(value = NotFoundException.class)
    public ResponseEntity<Object> exception(NotFoundException exception) {
        HttpStatus status = HttpStatus.NOT_FOUND; // 404
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }
    @ExceptionHandler(value = BadRequestException.class)
    public ResponseEntity<Object> exception(BadRequestException exception) {
        HttpStatus status = HttpStatus.BAD_REQUEST; // 404
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }

    @ExceptionHandler(value = InvalidTokenException.class)
    public ResponseEntity<Object> exception(InternalErrorException exception) {
        HttpStatus status = HttpStatus.NOT_FOUND; // 404
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }
}

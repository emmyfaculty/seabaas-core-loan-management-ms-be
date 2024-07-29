package com.bazaratech.seabaas.exceptions;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationExceptions(MethodArgumentNotValidException ex) {
        String errorMessage = ex.getBindingResult().getAllErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST, errorMessage),HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintValidationExceptions(ConstraintViolationException ex) {

        String errorMessage = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST,errorMessage),HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientFundsExceptions(InsufficientFundsException exception) {

        HttpStatus status = HttpStatus.EXPECTATION_FAILED;
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }

    @ExceptionHandler(value = InternalErrorException.class)
    public ResponseEntity<Object> exception(InternalErrorException exception) {
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR; // 500
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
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
    public ResponseEntity<Object> exception(InvalidTokenException exception) {
        HttpStatus status = HttpStatus.NOT_FOUND; // 404
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }

    @ExceptionHandler(value = LoanLiquidationException.class)
    public ResponseEntity<Object> handleLoanLiquidationException(LoanLiquidationException exception) {
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getLocalizedMessage()),exception.getHttpStatus());
    }


    @ExceptionHandler(value = LoanModificationException.class)
    public ResponseEntity<Object> handleLoanModificationException(LoanModificationException exception) {
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getLocalizedMessage()),exception.getHttpStatus());
    }

    @ExceptionHandler(value = AccountOperationException.class)
    public ResponseEntity<Object> handleAccountOperationException(LoanModificationException exception) {
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getLocalizedMessage()),exception.getHttpStatus());
    }

    @ExceptionHandler(value = LoanRestructuringException.class)
    public ResponseEntity<Object> exception(LoanRestructuringException exception) {
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getMessage()),exception.getHttpStatus());
    }

    @ExceptionHandler(value = UnAuthorizedAccess.class)
    public ResponseEntity<Object> exception(UnAuthorizedAccess exception) {
        HttpStatus status = HttpStatus.UNAUTHORIZED;
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }

    @ExceptionHandler(CustomerKYCException.class)
    public ResponseEntity<Object> handleCustomerKYCExceptions(CustomerKYCException exception) {
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getMessage()),exception.getHttpStatus());
    }
}

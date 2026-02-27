package co.peerless.seabaas.exceptions;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationExceptions(MethodArgumentNotValidException ex) {
        log.error("An exception occurred -- {}", ex.getLocalizedMessage(), ex);
        String errorMessage = ex.getBindingResult().getAllErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST, errorMessage),HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintValidationExceptions(ConstraintViolationException ex) {
        log.error("An exception occurred -- {}", ex.getLocalizedMessage(), ex);

        String errorMessage = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST,errorMessage),HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        log.error("Invalid parameter value -- {}", ex.getLocalizedMessage(), ex);
        
        String parameterName = ex.getName();
        String providedValue = ex.getValue() != null ? ex.getValue().toString() : "null";
        String requiredType = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown";
        
        String errorMessage;
        // If it's an enum type, provide more helpful message with valid values
        if (ex.getRequiredType() != null && ex.getRequiredType().isEnum()) {
            Object[] enumConstants = ex.getRequiredType().getEnumConstants();
            String validValues = java.util.Arrays.stream(enumConstants)
                    .map(Object::toString)
                    .collect(Collectors.joining(", "));
            errorMessage = String.format("Invalid value '%s' for parameter '%s'. Valid values are: %s", 
                    providedValue, parameterName, validValues);
        } else {
            errorMessage = String.format("Invalid value '%s' for parameter '%s'. Expected type: %s", 
                    providedValue, parameterName, requiredType);
        }
        
        return new ResponseEntity<>(new ErrorResponse(HttpStatus.BAD_REQUEST, errorMessage), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(OutstandingBalanceException.class)
    public ResponseEntity<ErrorResponse> handleOutstandingBalanceException(OutstandingBalanceException ex) {
        log.error("An exception occurred -- {}", ex.getLocalizedMessage(), ex);

        HttpStatus status = HttpStatus.BAD_REQUEST; // 500
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        ex.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,ex.getMessage()),status);
    }

    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientFundsExceptions(InsufficientFundsException exception) {

        HttpStatus status = HttpStatus.EXPECTATION_FAILED;
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }


    @ExceptionHandler(value = AuthenticationException.class)
    public ResponseEntity<Object> handleAuthenticationException(Exception exception) {
        HttpStatus status = HttpStatus.BAD_REQUEST; // 400
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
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

    @ExceptionHandler(value = Exception.class)
    public ResponseEntity<Object> exception(Exception exception) {
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR; // 500
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }

    @ExceptionHandler(value = NotFoundException.class)
    public ResponseEntity<Object> exception(NotFoundException exception) {
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
        HttpStatus status = HttpStatus.NOT_FOUND; // 404
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }
    @ExceptionHandler(value = BadRequestException.class)
    public ResponseEntity<Object> exception(BadRequestException exception) {
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
        HttpStatus status = HttpStatus.BAD_REQUEST; // 400
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }

    @ExceptionHandler(value = DuplicateRequestException.class)
    public ResponseEntity<Object> handleDuplicateRequestException(DuplicateRequestException exception) {
        log.warn("Duplicate request detected -- {}", exception.getMessage());
        HttpStatus status = HttpStatus.CONFLICT; // 400
        return new ResponseEntity<>(new ErrorResponse(status, exception.getMessage()), status);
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
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getLocalizedMessage()),exception.getHttpStatus());
    }


    @ExceptionHandler(value = LoanModificationException.class)
    public ResponseEntity<Object> handleLoanModificationException(LoanModificationException exception) {
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getLocalizedMessage()),exception.getHttpStatus());
    }

    @ExceptionHandler(value = AccountOperationException.class)
    public ResponseEntity<Object> handleAccountOperationException(AccountOperationException exception) {
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
        // converting the stack trace to String
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getLocalizedMessage()),exception.getHttpStatus());
    }

    @ExceptionHandler(value = LoanRestructuringException.class)
    public ResponseEntity<Object> exception(LoanRestructuringException exception) {
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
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

    @ExceptionHandler(co.peerless.seabaas.exceptions.AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationExceptions(co.peerless.seabaas.exceptions.AuthenticationException exception) {
        log.error("An exception occurred -- {}", exception.getLocalizedMessage(), exception);
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(exception.getHttpStatus(),exception.getMessage()),exception.getHttpStatus());
    }

    @ExceptionHandler(ExcelProcessingException.class)
    public ResponseEntity<Object> handleExcelProcessingException(ExcelProcessingException exception) {
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        exception.printStackTrace(printWriter);
        return new ResponseEntity<>(new ErrorResponse(status,exception.getMessage()),status);
    }
}

package co.peerless.seabaas.exceptions;

public class LoanRepaymentException extends RuntimeException {
    public LoanRepaymentException(String message) {
        super(message);
    }

    protected LoanRepaymentException(String message, Throwable cause) {
        super(message, cause);
    }
}

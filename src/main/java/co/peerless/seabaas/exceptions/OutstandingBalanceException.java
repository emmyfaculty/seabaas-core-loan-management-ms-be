package co.peerless.seabaas.exceptions;

public class OutstandingBalanceException extends RuntimeException {
    public OutstandingBalanceException(String message) {
        super(message);
    }
}
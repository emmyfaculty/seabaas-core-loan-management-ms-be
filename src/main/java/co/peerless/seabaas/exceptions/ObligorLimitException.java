package co.peerless.seabaas.exceptions;

public class ObligorLimitException extends RuntimeException {
    
    public ObligorLimitException(String message) {
        super(message);
    }
    
    public ObligorLimitException(String message, Throwable cause) {
        super(message, cause);
    }
}
package co.peerless.seabaas.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class UnProcessableEntityException extends RuntimeException{

    public UnProcessableEntityException(final String message) {
        super(message);
    }

    public UnProcessableEntityException(final String message, final Throwable cause) {
        super(message, cause);
    }
}

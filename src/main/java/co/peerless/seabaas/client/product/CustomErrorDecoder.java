package co.peerless.seabaas.client.product;

import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.exceptions.UnAuthorizedAccess;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;

import java.util.concurrent.TimeoutException;

@Slf4j
public class CustomErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        if (response.status() == HttpStatus.NOT_FOUND.value()) {
            // Handle the 404 response here
            log.info("CustomErrorDecoder | decode | Resource not found for methodKey: {} body {}", methodKey, response.body());
            return new NotFoundException("Not found");
        }
        else if (response.status() == HttpStatus.UNAUTHORIZED.value()){
            return new UnAuthorizedAccess("Invalid or expired token");
        }
        else if (response.status() == HttpStatus.REQUEST_TIMEOUT.value()){
            return new TimeoutException("Request timed out. "+response.reason());
        }
        // For other status codes, let Feign handle the error
        return new ErrorDecoder.Default().decode(methodKey, response);
    }
}

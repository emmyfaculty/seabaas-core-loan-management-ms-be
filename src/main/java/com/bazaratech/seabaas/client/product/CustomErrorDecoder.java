package com.bazaratech.seabaas.client.product;

import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.http.HttpStatus;

import java.util.concurrent.TimeoutException;

public class CustomErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        if (response.status() == HttpStatus.NOT_FOUND.value()) {
            // Handle the 404 response here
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

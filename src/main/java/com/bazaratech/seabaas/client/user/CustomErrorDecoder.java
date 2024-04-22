package com.bazaratech.seabaas.client.user;

import com.bazaratech.seabaas.exceptions.NotFoundException;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.http.HttpStatus;

public class CustomErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        if (response.status() == HttpStatus.NOT_FOUND.value()) {
            // Handle the 404 response here
            return new NotFoundException("Record not found");
        }
        // For other status codes, let Feign handle the error
        return new Default().decode(methodKey, response);
    }
}

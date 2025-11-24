package co.peerless.seabaas.client.product;

import co.peerless.seabaas.client.customer.management.CustomerManagementErrorResponseDto;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.exceptions.UnAuthorizedAccess;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeoutException;

@Slf4j
public class CustomErrorDecoder implements ErrorDecoder {

    private final ObjectMapper objectMapper;

    public CustomErrorDecoder() {
        this.objectMapper = new ObjectMapper();
    }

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
        else if (response.status() == HttpStatus.BAD_REQUEST.value()) {
            // Parse error response body to extract error message
            String errorMessage = extractErrorMessage(response);
            return new BadRequestException(errorMessage);
        }
        // For other status codes, let Feign handle the error
        return new ErrorDecoder.Default().decode(methodKey, response);
    }

    private String extractErrorMessage(Response response) {
        try {
            if (response.body() != null) {
                InputStream inputStream = response.body().asInputStream();
                CustomerManagementErrorResponseDto errorResponse = objectMapper.readValue(
                    inputStream, CustomerManagementErrorResponseDto.class);
                
                if (errorResponse != null && errorResponse.getError() != null) {
                    return errorResponse.getError();
                }
            }
        } catch (IOException e) {
            // If parsing fails, return a generic error message
            return "Bad request: " + response.reason();
        }
        return "Bad request: " + response.reason();
    }
}

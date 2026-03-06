package co.peerless.seabaas.client.customer.enquiries;

import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.CustomerKYCException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service("customerEnquiriesProfileRetrieverService")
@Slf4j
public class CustomerEnquiriesProfileRetrieverService {

    private final CustomerEnquiriesClient customerEnquiriesClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    @Autowired
    public CustomerEnquiriesProfileRetrieverService(
            CustomerEnquiriesClient customerEnquiriesClient,
            @Value("${customerEnquiryAPIKey}") String apiKey) {
        this.customerEnquiriesClient = customerEnquiriesClient;
        this.objectMapper = new ObjectMapper();
        this.apiKey = apiKey;
    }

    public CustomerEnquiriesProfileResponseDto.CustomerProfileDto retrieveCustomerProfile(String customerId, String token) {
        try {
            log.info("CustomerEnquiriesProfileRetrieverService | retrieveCustomerProfile | Calling fetchCustomerById endpoint for customerId [{}]", customerId);
            String accessToken = "Bearer " + token;
            ResponseEntity<CustomerEnquiriesProfileResponseDto> response = customerEnquiriesClient.fetchCustomerById(customerId, accessToken);
            log.info("CustomerEnquiriesProfileRetrieverService | retrieveCustomerProfile | fetchCustomerById endpoint called successfully for customerId [{}]", customerId);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().getData() != null) {
                return response.getBody().getData();
            } else {
                log.info("CustomerEnquiriesProfileRetrieverService | retrieveCustomerProfile | No customer profile found for customer with customerId [{}]", customerId);
                throw new CustomerKYCException("No customer profile found for customer with customerId [" + customerId + "]", HttpStatus.NOT_FOUND);
            }
        } catch (BadRequestException e) {
            // BadRequestException is thrown by CustomErrorDecoder with parsed error message
            log.error("CustomerEnquiriesProfileRetrieverService | retrieveCustomerProfile | " +
                            "Bad request error for customer [customerId=" + customerId + "] from customer-management: {}",
                    e.getMessage());
            throw e;
        } catch (FeignException e) {
            // Handle FeignException to extract error message from response body
            String errorMessage = extractErrorMessageFromFeignException(e);
            log.error("CustomerEnquiriesProfileRetrieverService | retrieveCustomerProfile | " +
                            "FeignException occurred trying to retrieve the profile for customer [customerId=" + customerId + "] from customer-management: {}",
                    errorMessage);
            throw new BadRequestException(errorMessage);
        } catch (Exception exception) {
            exception.printStackTrace();
            log.error("CustomerEnquiriesProfileRetrieverService | retrieveCustomerProfile | " +
                            "Exception occurred trying to retrieve the profile for customer [customerId=" + customerId + "] from customer-management | Exception details: {}",
                    exception.getLocalizedMessage(), exception);
            throw new InternalErrorException("Exception occurred trying to retrieve the profile for customer [customerId=" + customerId + "] from customer-management : Exception " +
                    exception.getLocalizedMessage());
        }
    }

    private String extractErrorMessageFromFeignException(FeignException e) {
        try {
            if (e.responseBody().isPresent()) {
                String responseBody = new String(e.responseBody().get().array());
                CustomerManagementErrorResponseDto errorResponse = objectMapper.readValue(
                    responseBody, CustomerManagementErrorResponseDto.class);
                
                if (errorResponse != null && errorResponse.getError() != null) {
                    return errorResponse.getError();
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to parse error response from FeignException: {}", ex.getMessage());
        }
        return e.getMessage() != null ? e.getMessage() : "Error occurred while calling customer-management service";
    }
}

package co.peerless.seabaas.client.customer.management;

import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.CustomerKYCException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class CustomerProfileRetrieverService {

    private CustomerManagementClient customerManagementClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public CustomerProfileRetrieverService(CustomerManagementClient customerManagementClient) {
        this.customerManagementClient = customerManagementClient;
        this.objectMapper = new ObjectMapper();
    }

    public CustomerProfileResponseDto.CustomerProfileDto retrieveCustomerProfile(String token, String customerId) {
        String accessToken = !token.isEmpty() ? token : CommonUtil.getCurrentUserToken();
        accessToken = "Bearer " + accessToken;
        log.info("access token: {}", accessToken);
        try {
            ResponseEntity<CustomerProfileResponseDto> response = customerManagementClient.fetchCustomerProfile(customerId, accessToken);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().getCustomerProfile() != null) {
                return response.getBody().getCustomerProfile();
            } else {
                log.info("CustomerProfileRetrieverService | retrieveCustomerProfile | No customer profile found for customer with customerId [{}]", customerId);
                throw new CustomerKYCException("No customer profile found for customer with customerId [" + customerId + "]", HttpStatus.NOT_FOUND);
            }
        } catch (BadRequestException e) {
            // BadRequestException is thrown by CustomErrorDecoder with parsed error message
            log.error("CustomerProfileRetrieverService | retrieveCustomerProfile | " +
                            "Bad request error for customer [customerId=" + customerId + "] from customer-management: {}",
                    e.getMessage());
            throw e;
        } catch (FeignException e) {
            // Handle FeignException to extract error message from response body
            String errorMessage = extractErrorMessageFromFeignException(e);
            log.error("CustomerProfileRetrieverService | retrieveCustomerProfile | " +
                            "FeignException occurred trying to retrieve the profile for customer [customerId=" + customerId + "] from customer-management: {}",
                    errorMessage);
            throw new BadRequestException(errorMessage);
        } catch (Exception exception) {
            log.error("CustomerProfileRetrieverService | retrieveCustomerProfile | " +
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

package com.bazaratech.seabaas.client.customer.management;

import com.bazaratech.seabaas.exceptions.CustomerKYCException;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.util.CommonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class CustomerProfileRetrieverService {

    private CustomerManagementClient customerManagementClient;

    @Autowired
    public CustomerProfileRetrieverService(CustomerManagementClient customerManagementClient) {
        this.customerManagementClient = customerManagementClient;
    }

    public CustomerProfileResponseDto.CustomerProfileDto retrieveCustomerProfile(String customerId) {
        String accessToken = CommonUtil.getCurrentUserToken();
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
        } catch (Exception exception) {
            log.error("CustomerProfileRetrieverService | retrieveCustomerProfile | " +
                            "Exception occurred trying to retrieve the profile for customer [customerId=" + customerId + "] from customer-management | Exception details",
                    exception.getLocalizedMessage());
            throw new InternalErrorException("Exception occurred trying to retrieve the profile for customer [customerId=" + customerId + "] from customer-management : Exception " +
                    exception.getLocalizedMessage());
        }
    }
}

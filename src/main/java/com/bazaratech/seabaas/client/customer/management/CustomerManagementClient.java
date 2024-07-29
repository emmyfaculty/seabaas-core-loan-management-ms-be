package com.bazaratech.seabaas.client.customer.management;

import com.bazaratech.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "customer-management", url = "${client.integrations.customer-management-endpoint}", configuration = FeignClientConfig.class)
public interface CustomerManagementClient {

    @GetMapping(value = "${client.integrations.customer-management-account-profile-uri}/{customerId}", produces = MediaType.APPLICATION_JSON_VALUE )
    ResponseEntity<CustomerProfileResponseDto> fetchCustomerProfile(@PathVariable("customerId") String customerId, @RequestHeader("Authorization") String authorization);
}

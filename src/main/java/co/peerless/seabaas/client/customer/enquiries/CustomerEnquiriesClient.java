package co.peerless.seabaas.client.customer.enquiries;

import co.peerless.seabaas.configs.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "customer-enquiries", url = "${client.integrations.customer-enquiries-endpoint}", configuration = FeignClientConfig.class)
public interface CustomerEnquiriesClient {

    @GetMapping(value = "${client.integrations.get-customer-by-id}/{customerId}", produces = MediaType.APPLICATION_JSON_VALUE )
//    ResponseEntity<CustomerEnquiriesProfileResponseDto> fetchCustomerById(@PathVariable("customerId") String customerId, @RequestHeader("x-api-key") String apiKey);
    ResponseEntity<CustomerEnquiriesProfileResponseDto> fetchCustomerById(@PathVariable("customerId") String customerId,  @RequestHeader("Authorization") String token);
}

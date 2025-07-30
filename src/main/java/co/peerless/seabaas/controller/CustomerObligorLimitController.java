package co.peerless.seabaas.controller;


import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.dto.CustomerObligorLimitDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.services.CustomerObligorLimitService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Defined ObligorLimit APIs for setting and updating obligor limit for individual customers
 */
@Tag(name = "Obligor Limit", description = "For setting and updating obligor limit for individual customers")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/customer-obligor-limit")
@Validated
public class CustomerObligorLimitController {

    private final CustomerObligorLimitService customerObligorLimitService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public CustomerObligorLimitController(CustomerObligorLimitService customerObligorLimitService, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.customerObligorLimitService = customerObligorLimitService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    /**
     * Defines endpoint for setting obligor limit for a customer
     * @param customerObligorLimitDto - The obligor payload containing the limit to be applied.
     * @param httpServletRequest
     * @return - The response containing the customer obligor limit set for the specified customer
     */
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('AUTHORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS') or " +
            "hasAuthority('AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<CustomerObligorLimitDto>> setCustomerObligorLimit(
            @RequestBody @Valid CustomerObligorLimitDto customerObligorLimitDto,
            HttpServletRequest httpServletRequest) {

        ResponseStatusDto statusDto = new ResponseStatusDto();

        customerObligorLimitDto = customerObligorLimitService.updateCustomerObligorLimit(customerObligorLimitDto);

        if(customerObligorLimitDto != null) {
            statusDto.setStatusDesc("Success");
            statusDto.setStatusCode("0");

        } else {
            statusDto.setStatusDesc("Not Found");
            statusDto.setStatusCode("-1");
        }

        return ResponseEntity.ok(new ResponseBodyWrapperDto<>(statusDto, customerObligorLimitDto));

    }

    /**
     * Defines endpoint for fetching obligor limit for the specified Customer id
     * @param authorizationHeader - The authorization token
     * @param customerId - The Id of the customer
     * @return - The response containing the customer obligor limit set for the specified customer
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<CustomerObligorLimitDto>> getCustomerObligorLimit(
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestParam @Valid String customerId) {

       // String token = retrieveToken(authorizationHeader);

        CustomerObligorLimitDto customerObligorLimitDto = customerObligorLimitService.getCustomerObligorLimit(customerId);

        ResponseStatusDto statusDto = new ResponseStatusDto();

        if(customerObligorLimitDto != null) {
            statusDto.setStatusDesc("Success");
            statusDto.setStatusCode("0");

        } else {
            statusDto.setStatusDesc("Not Found");
            statusDto.setStatusCode("-1");
        }

        return ResponseEntity.ok(new ResponseBodyWrapperDto<>(statusDto, customerObligorLimitDto));

    }
}

package com.bazaratech.seabaas.controller;


import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.CustomerObligorLimitDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.services.CustomerObligorLimitService;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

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

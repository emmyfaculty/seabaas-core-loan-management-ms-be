package com.bazaratech.seabaas.controller;


import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.CustomerObligorLimitDto;
import com.bazaratech.seabaas.dto.request.OverdraftContractDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.services.AccuralRecordService;
import com.bazaratech.seabaas.services.CustomerObligorLimitService;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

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

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<CustomerObligorLimitDto>> setCustomerObligorLimit(
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestBody @Valid CustomerObligorLimitDto customerObligorLimitDto,
            HttpServletRequest httpServletRequest) {

        String token = retrieveToken(authorizationHeader);

        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        CommonUtil.validateThatUserHasTheLoanAuthorizerAuthority(userProfile);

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

        String token = retrieveToken(authorizationHeader);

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

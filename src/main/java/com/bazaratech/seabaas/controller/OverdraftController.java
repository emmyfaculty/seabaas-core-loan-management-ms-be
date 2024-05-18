package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.services.OverdraftService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.repository.query.Param;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Overdraft", description = "Overdraft services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/overdraft")
public class OverdraftController {

    private final OverdraftService overdraftService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public OverdraftController(OverdraftService overdraftService, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.overdraftService = overdraftService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @GetMapping(value = "/create_contract",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> createOverdraftContract(
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestParam(value = "customerId", required = true) UUID customerID,
            @RequestParam(value = "loanProductId", required = true) UUID loanProductId,
            @RequestParam(value = "accountNumber", required = true) String accountNumber,
            @RequestParam(value = "accountUUID", required = true) UUID accountUUID,
            @RequestParam(value = "principal", required = true) String principal,
            @RequestParam(value = "interestRate", required = true) String interestRate,
            HttpServletRequest httpServletRequest) {

        String token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);



        overdraftService.CreateOverdraftContract(customerID, loanProductId, accountNumber, accountUUID, userProfile, token);
        
                
            return ResponseEntity.ok("Success");
        // code here
    }


    
}

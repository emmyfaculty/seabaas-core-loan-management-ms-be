package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.services.EODService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.UUIDEditor;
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

@Tag(name = "EOD", description = "End of day services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/EOD")
public class EODController {
    private final EODService eodService;
    private final AuthTokenValidatorService authTokenValidatorService;
    private final HttpServletRequest httpServletRequest;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final Logger log = LoggerFactory.getLogger(this.getClass());

    public EODController(EODService eodService, AuthTokenValidatorService authTokenValidatorService, HttpServletRequest httpServletRequest, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.eodService = eodService;
        this.authTokenValidatorService = authTokenValidatorService;
        this.httpServletRequest = httpServletRequest;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @GetMapping(value = "/run",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> getLoanActivityByLoanId(
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username) {

        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        eodService.runEODService(populateUserDetails(userId,username, null), httpServletRequest, token, userProfile);
        
        return ResponseEntity.ok().build();
    }



    private RequestBodyWrapperDto populateUserDetails(UUID id, String username, UUID loanId){
        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
        PermissionDto permission = new PermissionDto();
        UserDto user = new UserDto();
        LoanDto loan = new LoanDto();
        user.setId(id);
        user.setUsername(username);
        permission.setUser(user);
        request.setLoan(loan);
        request.setPermission(permission);
        return request;
    }

}

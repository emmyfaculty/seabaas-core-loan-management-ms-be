package com.bazaratech.seabaas.corporate.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.services.CorporateEODService;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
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

import static com.bazaratech.seabaas.corporate.utils.CorporateCommonUtil.retrieveToken;

@Tag(name = "EOD", description = "End of day services API")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/corporate-loans/eod")
public class CorporateEodController {
    private final CorporateEODService eodService;
    private final HttpServletRequest httpServletRequest;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    UserProfileDto userProfile = new UserProfileDto();
    String token = "Token";

    public CorporateEodController(CorporateEODService eodService, HttpServletRequest httpServletRequest, RetrieveUserDetailsService retrieveUserDetailsService) {
        this.eodService = eodService;
        this.httpServletRequest = httpServletRequest;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @GetMapping(value = "/run",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> getLoanActivityByLoanId(@RequestHeader("Authorization") String authorizationHeader) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        eodService.runEODService(httpServletRequest, token, userProfile);
        
        return ResponseEntity.ok().build();
    }

}

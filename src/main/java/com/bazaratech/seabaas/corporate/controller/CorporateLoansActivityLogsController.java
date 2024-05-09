package com.bazaratech.seabaas.corporate.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.models.CorporateLoanActivityModel;
import com.bazaratech.seabaas.corporate.services.CorporateLoanActivityService;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static com.bazaratech.seabaas.corporate.utils.CorporateCommonUtil.retrieveToken;

@Tag(name = "Corporate Loan-Activity", description = "Corporate Loan Activity Logs APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/corporate-loans")
public class CorporateLoansActivityLogsController {

    private final CorporateLoanActivityService loanActivityService;
    private final HttpServletRequest httpServletRequest;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    UserProfileDto userProfile = new UserProfileDto();
    String token = "Token";

    public CorporateLoansActivityLogsController(CorporateLoanActivityService loanActivityService,
                                                HttpServletRequest httpServletRequest,
                                                RetrieveUserDetailsService retrieveUserDetailsService) {
        this.loanActivityService = loanActivityService;
        this.httpServletRequest = httpServletRequest;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @GetMapping(value = "/loan-activity-log/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<CorporateLoanActivityModel>>> getLoanActivityByLoanId(
            @RequestHeader("Authorization") String authorizationHeader,@PathVariable UUID loanId) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanActivityService.getLoanActivityByLoanId(loanId, httpServletRequest, userProfile, token));
    }
}

package com.bazaratech.seabaas.corporate.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.services.CorporateLoanActivityService;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.services.LoanActivityService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Loan-Activity", description = "Loan Activity Logs APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/corporate-loans")
public class CorporateLoansActivityLogsController {

    private final CorporateLoanActivityService loanActivityService;
    private final HttpServletRequest httpServletRequest;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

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
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanActivityModel>>> getLoanActivityByLoanId(
            @RequestHeader("accessToken") String token,
            @PathVariable UUID loanId,
            @RequestParam UUID userId,
            @RequestParam String username) {

        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        RequestBodyWrapperDto requestBody = populateUserDetails(userId, username);
        return ResponseEntity.ok(loanActivityService.getLoanActivityByLoanId(loanId, requestBody, httpServletRequest, userProfile, token));
    }

    private RequestBodyWrapperDto populateUserDetails(UUID id, String username) {
        RequestBodyWrapperDto requestBody = new RequestBodyWrapperDto();
        PermissionDto permission = new PermissionDto();
        UserDto user = new UserDto();
        LoanDto loan = new LoanDto();

        user.setId(id);
        user.setUsername(username);
        permission.setUser(user);
        requestBody.setLoan(loan);
        requestBody.setPermission(permission);

        return requestBody;
    }
}

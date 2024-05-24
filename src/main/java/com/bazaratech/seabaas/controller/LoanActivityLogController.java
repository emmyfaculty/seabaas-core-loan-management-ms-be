package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.services.CorporateLoanActivityService;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.services.LoanActivityService;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.repository.query.Param;
import org.springframework.http.HttpHeaders;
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

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Loan-Activity", description = "Loan Activity Logs APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans")
public class LoanActivityLogController {

    private final LoanActivityService loanActivityService;
    private final CorporateLoanActivityService corporateLoanActivityService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

    public LoanActivityLogController(LoanActivityService loanActivityService,
                                     CorporateLoanActivityService corporateLoanActivityService,
                                     RetrieveUserDetailsService retrieveUserDetailsService) {
        this.loanActivityService = loanActivityService;
        this.corporateLoanActivityService = corporateLoanActivityService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @GetMapping(value = "/loan-activity-log/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanActivityModel>>> getLoanActivityByLoanId(
            @PathVariable UUID loanId,
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            HttpServletRequest httpServletRequest) {

        // Step 1: Retrieve the token
        String token = retrieveToken(authorizationHeader);

        // Step 2: Get user profile details
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        // Ensure userProfile is not null
        if (userProfile == null) {
            throw new IllegalArgumentException("User profile cannot be null");
        }

        // Step 3: Check loan type and call the appropriate service method
        if (isCorporateLoan(loanType)) {
            return ResponseEntity.ok(corporateLoanActivityService.getLoanActivityByLoanId(loanId, httpServletRequest, userProfile, token));
        } else {
            return ResponseEntity.ok(loanActivityService.getLoanActivityByLoanId(loanId, httpServletRequest, userProfile, token));
        }
    }

}

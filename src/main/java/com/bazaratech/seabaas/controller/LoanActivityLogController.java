package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.model.lms.LoanActivityModel;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Defines Loan Activity APIs
 */
@Tag(name = "Loan-Activity", description = "Loan Activity Logs APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans")
public class LoanActivityLogController {

    private final LoanActivityService loanActivityService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;

    public LoanActivityLogController(LoanActivityService loanActivityService,
                                     RetrieveUserDetailsService retrieveUserDetailsService) {
        this.loanActivityService = loanActivityService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
    }

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    /**
     * Defines an endpoint for fetching activities for the specified loan Id
     * @param loanId - The ID of the loan
     * @param loanType - The type of loan
     * @param httpServletRequest
     * @return - List of all logged activities
     */
    @GetMapping(value = "/loan-activity-log/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanActivityModel>>> getLoanActivityByLoanId(
            @PathVariable UUID loanId,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            HttpServletRequest httpServletRequest) {

        // Step 2: Get user profile details
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();

        // Ensure userProfile is not null
        if (userProfile == null) {
            throw new IllegalArgumentException("User profile cannot be null");
        }
        // Step 3: Check loan type and call the appropriate service method
            return ResponseEntity.ok(loanActivityService.getLoanActivityByLoanId(loanId, httpServletRequest, userProfile));
        }

}

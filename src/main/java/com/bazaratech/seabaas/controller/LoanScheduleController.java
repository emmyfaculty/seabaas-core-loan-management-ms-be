package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.services.CorporateLoanRepaymentScheduleService;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.repository.query.Param;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.enums.LoanScheduleType;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
import com.bazaratech.seabaas.services.LoanService;
import com.bazaratech.seabaas.util.CommonUtil;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Loan-Schedule", description = "Loan Schedule and Liquidation APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loanSchedule")
@Validated
public class LoanScheduleController {

    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final CorporateLoanRepaymentScheduleService corporateLoanRepaymentScheduleService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final HttpServletRequest httpServletRequest;
    String token = "Token";


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Autowired
    public LoanScheduleController(
                                  LoanRepaymentScheduleService loanRepaymentScheduleService,
                                  CorporateLoanRepaymentScheduleService corporateLoanRepaymentScheduleService, RetrieveUserDetailsService retrieveUserDetailsService, HttpServletRequest httpServletRequest) {
        this.corporateLoanRepaymentScheduleService = corporateLoanRepaymentScheduleService;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.httpServletRequest = httpServletRequest;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;

    }

    @Operation(summary = "Generate repayment schedule", description = "Generate repayment schedule for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "generate-schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentSchedule(@PathVariable("loanId") UUID loanId, @RequestHeader("Authorization") String authorizationHeader,
                                                                         @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data", corporateLoanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, token, httpServletRequest, userProfile));
      
        response.put("data", loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, token, httpServletRequest, userProfile, LoanScheduleType.NEW));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Get repayment schedule list", description = "Retrieve the repayment schedule list for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "get-schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getRepaymentScheduleList(@PathVariable("loanId") UUID loanId,
                                                                        @RequestHeader("Authorization") String authorizationHeader,
                                                                        @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){
        token = retrieveToken(authorizationHeader);
        UserProfileDto userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data", corporateLoanRepaymentScheduleService.getLoanRepaymentScheduleList(loanId,token, httpServletRequest, userProfile));
        response.put("data", loanRepaymentScheduleService.getLoanRepaymentScheduleList(loanId,token, httpServletRequest, userProfile));

        return ResponseEntity.ok(response);
    }
    
}

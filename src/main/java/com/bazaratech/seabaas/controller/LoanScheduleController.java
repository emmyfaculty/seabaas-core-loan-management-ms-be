package com.bazaratech.seabaas.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Loan-Schedule", description = "Loan Schedule and Liquidation APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loanSchedule")
@Validated
public class LoanScheduleController {

    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final LoanService loanService;
    private final AuthTokenValidatorService authTokenValidatorService;
    private final HttpServletRequest httpServletRequest;


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Autowired
    public LoanScheduleController(LoanService loanService, 
    LoanRepaymentScheduleService loanRepaymentScheduleService, 
    AuthTokenValidatorService authTokenValidatorService, 
    HttpServletRequest httpServletRequest) {
        this.httpServletRequest = httpServletRequest;
        this.authTokenValidatorService = authTokenValidatorService;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.loanService = loanService;

    }

    @Operation(summary = "Generate repayment schedule", description = "Generate repayment schedule for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "generate-schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentSchedule(@PathVariable("loanId") UUID loanId,
                                                                         @RequestHeader(value = "accessToken") String token,
                                                                         @RequestParam("userId") UUID userId,
                                                                         @RequestParam("username") String username){

        CommonUtil.validateToken(authTokenValidatorService,token);

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, token, populateUserDetails(userId,username,loanId), httpServletRequest));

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
                                                                         @RequestHeader(value = "accessToken") String token,
                                                                         @RequestParam("userId") UUID userId,
                                                                         @RequestParam("username") String username){

        CommonUtil.validateToken(authTokenValidatorService,token);
        
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.getLoanRepaymentScheduleList(loanId,token, populateUserDetails(userId,username,loanId), httpServletRequest));

        return ResponseEntity.ok(response);
    } 


    @Operation(summary = "Creaete liquidation request", description = "Create loan liquidation request for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    public ResponseEntity<Map<String, Object>> liquidationReqest(@PathVariable("loanId") UUID loanId,
                                                                         @RequestHeader(value = "accessToken") String token,
                                                                         @RequestParam("userId") UUID userId,
                                                                         @RequestParam("username") String username){

        CommonUtil.validateToken(authTokenValidatorService,token);
        
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.getLoanRepaymentScheduleList(loanId,token, populateUserDetails(userId,username,loanId), httpServletRequest));

        return ResponseEntity.ok(response);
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

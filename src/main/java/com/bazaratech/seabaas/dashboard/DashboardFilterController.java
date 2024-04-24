package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Dashboard Filter", description = "Loan Management API")
@RestController
@CrossOrigin
@RequestMapping(value = "/api/v1/loans/dashboard-filter")
@Validated
public class DashboardFilterController {
    private final DashboardFilterService dashboardFilterService;
    private final AuthTokenValidatorService authTokenValidatorService;
    private final HttpServletRequest httpServletRequest;

    public DashboardFilterController(DashboardFilterService dashboardFilterService, AuthTokenValidatorService authTokenValidatorService, HttpServletRequest httpServletRequest) {
        this.dashboardFilterService = dashboardFilterService;
        this.authTokenValidatorService = authTokenValidatorService;
        this.httpServletRequest = httpServletRequest;
    }

    @Operation(summary = "Get all loan requests", description = "Retrieve a paginated list of all loan requests")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> loanRequestFilters(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username,
            @RequestParam(name = "loanStatus", required = false) LoanFilterRequestStatus loanStatus,
            @RequestParam(name = "branch", required = false) String branch,
            @RequestParam(name = "sentTo", required = false) ApprovalByEnum sentTo,
            @RequestParam(name = "initiatedBy", required = false) InitiatedByEnum initiatedBy,
            @RequestParam(value = "fromDate", required = false) String startDate,
            @RequestParam(value = "toDate", required = false) String endDate
    ) {

        CommonUtil.validateToken(authTokenValidatorService,token);

        return ResponseEntity.ok(dashboardFilterService.getAllLoanRequestsWithFilters(
                userId, populateUserDetails(userId,username),username, loanStatus, branch, sentTo, initiatedBy,startDate,endDate, CommonUtil.pageable(page, size), httpServletRequest));

    }

    @Operation(summary = "Get all loan records", description = "Retrieve a paginated list of all loan records")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/records", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> loanRecordFilters(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username,
            @RequestParam(name = "loanStatus", required = false) LoanFilterRecordStatus loanStatus,
            @RequestParam(name = "branch", required = false) String branch,
            @RequestParam(name = "sentTo", required = false) ApprovalByEnum sentTo,
            @RequestParam(name = "initiatedBy", required = false) InitiatedByEnum initiatedBy,
            @RequestParam(value = "fromDate", required = false) String startDate,
            @RequestParam(value = "toDate", required = false) String endDate
    ) {

        CommonUtil.validateToken(authTokenValidatorService,token);

        return ResponseEntity.ok(dashboardFilterService.getAllLoansRecordsWithFilters(
                userId, populateUserDetails(userId,username),username, loanStatus, branch, sentTo, initiatedBy,startDate,endDate, CommonUtil.pageable(page, size), httpServletRequest));

    }

    @Operation(summary = "Get all loan record by account number", description = "Retrieve a paginated list of all loan records attached to an account number")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchLoansByAccountNumber(@RequestHeader(value = "accessToken") String token,
                                                                                      @RequestParam("userId") UUID userId,
                                                                                      @RequestParam("username") String username,
                                                                                      @RequestParam(value = "accountNumber") @Pattern(regexp = "^\\d{10}$", message = "NUBAN account number must be 10 digits") String accountNumber,
                                                                                      @RequestParam(value = "loanStatus", required = false, defaultValue = "APPROVED") LoanStatus loanStatus,
                                                                                      @RequestParam(value = "requestStatus", required = false, defaultValue = "ACTIVE")RequestStatusEnum requestStatus,
                                                                                      @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                      @RequestParam(name = "size", defaultValue = "50") int size) {


        CommonUtil.validateToken(authTokenValidatorService,token);

        return ResponseEntity.ok(dashboardFilterService.fetchLoansByAccountNumber(accountNumber, loanStatus, requestStatus, CommonUtil.pageable(page, size),populateUserDetails(userId,username),httpServletRequest)).getBody();
    }

    @Operation(summary = "Get all loans updated within a specified date range")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "400", description = "Bad request", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests/updated-on", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoansByLastUpdatedOn(@RequestHeader(value = "accessToken") String token,
                                                                                  @RequestParam("userId") UUID userId,
                                                                                  @RequestParam("username") String username,
                                                                                        @RequestParam("fromDate") String startDate,
                                                                                        @RequestParam("toDate") String endDate,
                                                                                  @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                  @RequestParam(name = "size", defaultValue = "50") int size) {

        CommonUtil.validateToken(authTokenValidatorService,token);

        return ResponseEntity.ok(dashboardFilterService.getAllLoansByLastUpdatedOn(startDate, endDate,CommonUtil.pageable(page, size),populateUserDetails(userId,username),httpServletRequest)).getBody();
    }

    @Operation(summary = "Cancel a Loan", description = "This endpoint cancels a loan by its ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Loan cancelled successfully", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "404",description = "Loan not found", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500",description = "Internal Server Error", content = { @Content(schema = @Schema()) })
    })
    @DeleteMapping(value = "/{loanId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> cancelLoan(@PathVariable("loanId") UUID loanId, @RequestHeader(value = "accessToken") String token,
                                                                                  @RequestParam("userId") UUID userId,
                                                                                  @RequestParam("username") String username) {
        CommonUtil.validateToken(authTokenValidatorService,token);
        try {
            return ResponseEntity.ok(dashboardFilterService.cancelLoan(loanId, populateUserDetails(userId,username),httpServletRequest));
        } catch (NotFoundException e) {
            throw new NotFoundException("Loan with loan id: "+loanId+" not found");
        } catch (Exception e) {
            throw new InternalErrorException("An error occurred while deleting the loan");
        }
    }
    private RequestBodyWrapperDto populateUserDetails(UUID id, String username) {
        RequestBodyWrapperDto request = new RequestBodyWrapperDto();
        PermissionDto permission = new PermissionDto();
        UserDto user = new UserDto();
        user.setId(id);
        user.setUsername(username);
        permission.setUser(user);
        request.setPermission(permission);
        return request;
    }
}

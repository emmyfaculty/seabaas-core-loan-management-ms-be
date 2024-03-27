package com.bazaratech.seabaas.dashboard;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.ApprovalByEnum;
import com.bazaratech.seabaas.enums.InitiatedByEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFilterStatus;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Dashboard Filter", description = "Loan Management API")
@RestController
@CrossOrigin
@RequestMapping(value = "/api/v1/loans/dashboard-filter")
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
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoanRequests(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username,
            @RequestParam(name = "loanStatus", required = false) LoanFilterStatus loanStatus,
            @RequestParam(name = "branch", required = false) String branch,
            @RequestParam(name = "sentTo", required = false) ApprovalByEnum sentTo,
            @RequestParam(name = "initiatedBy", required = false) InitiatedByEnum initiatedBy
    ) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = getLoanState();

        if (initiatedBy != null && initiatedBy.equals(InitiatedByEnum.ME)){
            if (loanStageStatus.getOrDefault(loanStatus,null) != null){
                return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedByUserWithApplicationStage(pageable,populateUserDetails(userId,username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedByUserAndStage(pageable,populateUserDetails(userId,username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest));

        }
        else if (initiatedBy != null && initiatedBy.equals(InitiatedByEnum.MY_TEAM)){
            if (loanStageStatus.getOrDefault(loanStatus,null) != null){
                return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedByUserWithApplicationStage(pageable,populateUserDetails(userId,username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest));
            }
        }
        else if (initiatedBy != null && initiatedBy.equals(InitiatedByEnum.SYSTEM_WIDE)){
            if (loanStageStatus.getOrDefault(loanStatus,null) != null){
                return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedSystemWideWithApplicationStage(pageable,populateUserDetails(userId,username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedSystemWide(pageable,populateUserDetails(userId,username),httpServletRequest));

        }
        else if (sentTo != null && sentTo.equals(ApprovalByEnum.ME)){
            if (loanStageStatus.getOrDefault(loanStatus,null) != null) {
                return ResponseEntity.ok(dashboardFilterService.getAllLoansSentToMeWithApplicationStage(pageable, populateUserDetails(userId, username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllLoansSentToMe(pageable, populateUserDetails(userId, username), httpServletRequest));

        }else if (sentTo != null && sentTo.equals(ApprovalByEnum.MY_TEAM)){

        }else if (sentTo != null && sentTo.equals(ApprovalByEnum.SYSTEM_WIDE)) {
            if (loanStageStatus.getOrDefault(loanStatus, null) != null) {
                return ResponseEntity.ok(dashboardFilterService.getAllLoansSentSystemWideWithApplicationStage(pageable, populateUserDetails(userId, username),loanStageStatus.getOrDefault(loanStatus, null), httpServletRequest));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllLoansSentSystemWide(pageable, populateUserDetails(userId, username), httpServletRequest));
        }
        return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedSystemWide(pageable,populateUserDetails(userId,username), httpServletRequest));
        //return ResponseEntity.ok(loanService.fetchAllLoansWithFilters(initiator,approver,branch,loanStatus,pageable,populateUserDetails(userId,username, null),httpServletRequest));
    }


//Records
    @Operation(summary = "Get all loan records", description = "Retrieve a paginated list of all loan records")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/records", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoanRecords(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username,
            @RequestParam(name = "loanStatus", required = false) LoanFilterStatus loanStatus,
            @RequestParam(name = "branch", required = false) String branch,
            @RequestParam(name = "approvedBy", required = false) ApprovalByEnum approvalBy,
            @RequestParam(name = "createdBy", required = false) InitiatedByEnum createdBy
    ) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = getLoanState();

        if (createdBy != null && createdBy.equals(InitiatedByEnum.ME)){
            if (loanStageStatus.getOrDefault(loanStatus, null) != null) {
                return ResponseEntity.ok(dashboardFilterService.getAllLoansCreatedByUserAndApplicationStage(pageable,populateUserDetails(userId,username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllLoanRecordsCreatedByUser(pageable,populateUserDetails(userId,username), httpServletRequest));

        }
        else if (createdBy != null && createdBy.equals(InitiatedByEnum.MY_TEAM)){

        }
        else if (createdBy != null && createdBy.equals(InitiatedByEnum.SYSTEM_WIDE)){
            if (loanStageStatus.getOrDefault(loanStatus, null) != null) {
                return ResponseEntity.ok(dashboardFilterService.getAllLoansCreatedSystemWideWithApplicationStage(pageable, populateUserDetails(userId, username), loanStageStatus.getOrDefault(loanStatus, null), httpServletRequest));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllLoansCreatedSystemWide(pageable, populateUserDetails(userId, username), httpServletRequest));

        }
        else if (approvalBy != null && approvalBy.equals(ApprovalByEnum.ME)){
            if (loanStageStatus.getOrDefault(loanStatus, null) != null) {
                return ResponseEntity.ok(dashboardFilterService.getAllLoansApprovedByMeWithApplicationStage(userId, populateUserDetails(userId, username), loanStageStatus.getOrDefault(loanStatus, null), httpServletRequest, pageable));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllLoansApprovedByMe(userId, populateUserDetails(userId, username), httpServletRequest, pageable));
        }else if (approvalBy != null && approvalBy.equals(ApprovalByEnum.MY_TEAM)){

        }else if (approvalBy != null && approvalBy.equals(ApprovalByEnum.SYSTEM_WIDE)) {
            if (loanStageStatus.getOrDefault(loanStatus, null) != null) {
                return ResponseEntity.ok(dashboardFilterService.getAllApprovedLoansSystemWideWithApplicationStage(pageable, populateUserDetails(userId, username),loanStageStatus.getOrDefault(loanStatus, null),httpServletRequest));
            }
            return ResponseEntity.ok(dashboardFilterService.getAllApprovedLoansSystemWide(pageable, populateUserDetails(userId, username), httpServletRequest));
        }

        return ResponseEntity.ok(dashboardFilterService.getAllLoansCreatedSystemWide(pageable,populateUserDetails(userId,username), httpServletRequest));
    }




    @Deprecated
    @Operation(summary = "Get all loans approved by me")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/records/approved-by-me/{initiatorId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoansApprovedByMe(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestParam("userId") UUID userId,
                                                                                                     @RequestHeader(value = "accessToken") String token,
                                                                                                     @RequestParam("username") String username){

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        return ResponseEntity.ok(dashboardFilterService.getAllLoansApprovedByMe(userId, populateUserDetails(userId, username),httpServletRequest, pageable));
    }
    @Deprecated
    @Operation(summary = "Get all loans approved system-wide")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/records/approved-system-wide",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoansApprovedSystemWide(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestParam("userId") UUID userId,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("username") String username) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = getLoanState();

        return ResponseEntity.ok(dashboardFilterService.getAllApprovedLoansSystemWide(pageable, populateUserDetails(userId, username),httpServletRequest));
    }
    @Deprecated
    @Operation(summary = "Get all loans created by a specific user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/records/created-by-me/{initiatorId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllCreatedByUser(@RequestHeader(value = "accessToken") String token,
                                                                                      @PathVariable("initiatorId") UUID initiatorId,
                                                                                      @RequestParam("userId") UUID userId,
                                                                                      @RequestParam("loanStatus") LoanFilterStatus loanStatus,
                                                                                      @RequestParam("username") String username,
                                                                                      @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                      @RequestParam(name = "size", defaultValue = "50") int size) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }

        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = getLoanState();

        return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedByUserAndStage(pageable,populateUserDetails(userId,username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest)).getBody();
    }
    @Deprecated
    @Operation(summary = "Get all loans created system-wide")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/records/created-system-wide", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllCreatedSystemWide(@RequestHeader(value = "accessToken") String token,
                                                                                      @RequestParam("userId") UUID userId,
                                                                                      @RequestParam("username") String username,
                                                                                      @RequestParam("loanStatus") LoanFilterStatus loanStatus,
                                                                                      @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                      @RequestParam(name = "size", defaultValue = "50") int size) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = getLoanState();
        return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedSystemWide(pageable,populateUserDetails(userId,username), httpServletRequest)).getBody();
    }

    @Deprecated
    @Operation(summary = "Get all loans initiated by a user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests/initiated-by-user{initiatorId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllInitiatedByUser(@RequestHeader(value = "accessToken") String token,
                                                                                     @PathVariable("initiatorId") UUID initiatorId,
                                                                                     @RequestParam("userId") UUID userId,
                                                                                   @RequestParam("loanStatus") LoanFilterStatus loanStatus,
                                                                                     @RequestParam("username") String username,
                                                                                     @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                     @RequestParam(name = "size", defaultValue = "50") int size) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = getLoanState();

        return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedByUserAndStage(pageable,populateUserDetails(userId,username), loanStageStatus.getOrDefault(loanStatus,null), httpServletRequest)).getBody();
    }

    @Deprecated
    @Operation(summary = "Get all loans initiated system-wide")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests/initiated-system-wide", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllInitiatedSystemWide(@RequestHeader(value = "accessToken") String token,
                                                                                   @RequestParam("userId") UUID userId,
                                                                                   @RequestParam("username") String username,
                                                                                   @RequestParam("loanStatus") LoanFilterStatus loanStatus,
                                                                                   @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                   @RequestParam(name = "size", defaultValue = "50") int size) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus = getLoanState();
        return ResponseEntity.ok(dashboardFilterService.getAllLoansInitiatedSystemWide(pageable,populateUserDetails(userId,username),  httpServletRequest)).getBody();
    }

    @Deprecated
    @Operation(summary = "Get all loans sent to the user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests/sent-to-me{approverId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllSentToMe(@RequestHeader(value = "accessToken") String token,
                                                                                       @PathVariable("approverId") UUID approverId,
                                                                                       @RequestParam("userId") UUID userId,
                                                                                       @RequestParam("username") String username,
                                                                                       @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                       @RequestParam(name = "size", defaultValue = "50") int size) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }

        return ResponseEntity.ok(dashboardFilterService.getAllLoansSentToMe(pageable,populateUserDetails(userId,username),httpServletRequest)).getBody();
    }

    @Deprecated
    @Operation(summary = "Get all loans sent system-wide")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests/sent-system-wide", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllSentSystemWide(@RequestHeader(value = "accessToken") String token,
                                                                            @RequestParam("userId") UUID userId,
                                                                            @RequestParam("username") String username,
                                                                            @RequestParam(name = "page", defaultValue = "0") int page,
                                                                            @RequestParam(name = "size", defaultValue = "50") int size) {

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }

        return ResponseEntity.ok(dashboardFilterService.getAllLoansSentSystemWide(pageable,populateUserDetails(userId,username), httpServletRequest)).getBody();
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

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Pageable pageable;
        if (page == 0 && size == 0) {
            pageable = Pageable.unpaged();
        } else {
            pageable = Pageable.ofSize(size).withPage(page);
        }

        return ResponseEntity.ok(dashboardFilterService.getAllLoansByLastUpdatedOn(startDate, endDate,pageable,populateUserDetails(userId,username),httpServletRequest)).getBody();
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
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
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

    public Map<LoanFilterStatus, LoanActivityState> getLoanState(){
        Map<LoanFilterStatus, LoanActivityState> loanStageStatus =  new HashMap<>();
        loanStageStatus.put(LoanFilterStatus.DRAFT, LoanActivityState.DRAFT);
        loanStageStatus.put(LoanFilterStatus.PENDING, LoanActivityState.PENDING);
        loanStageStatus.put(LoanFilterStatus.REJECTED, LoanActivityState.REJECTED);
        loanStageStatus.put(LoanFilterStatus.PERFORMING, LoanActivityState.PERFORMING);
        loanStageStatus.put(LoanFilterStatus.NON_PERFORMING, LoanActivityState.NON_PERFORMING);

        return loanStageStatus;
    }
}

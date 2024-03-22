package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.auth.AuthTokenValidatorService;
import com.bazaratech.seabaas.dashboard.DashboardFilterService;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.request.LoanCheckerRequestDto;
import com.bazaratech.seabaas.dto.request.PermissionDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDraftDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.dto.request.UserDto;
import com.bazaratech.seabaas.dto.response.LoanResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.ApprovalByEnum;
import com.bazaratech.seabaas.enums.DashboardRetrievalLevelEnum;
import com.bazaratech.seabaas.enums.InitiatedByEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.exceptions.InternalErrorException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.exceptions.UnAuthorizedAccess;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;
import com.bazaratech.seabaas.services.LoanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Book-Loan", description = "Loan Booking APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans")
public class LoanController {
    private final LoanService loanService;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;
    private final AuthTokenValidatorService authTokenValidatorService;
    private final HttpServletRequest httpServletRequest;
    private final DashboardFilterService dashboardFilterService;

    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }
    @Autowired
    public LoanController(LoanService loanService, LoanRepaymentScheduleService loanRepaymentScheduleService, AuthTokenValidatorService authTokenValidatorService, HttpServletRequest httpServletRequest, DashboardFilterService systemEventsAuditService) {
        this.loanService = loanService;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.authTokenValidatorService = authTokenValidatorService;
        this.httpServletRequest = httpServletRequest;
        this.dashboardFilterService = systemEventsAuditService;
    }

    @Operation(summary = "Create a new Loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "400", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
        })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> create(@Valid @RequestHeader(value = "accessToken") String token,
                                                                              @RequestBody RequestBodyWrapperDto request, BindingResult result){
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        if (result != null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        return ResponseEntity.ok(loanService.createLoan(request, token, httpServletRequest));
    }

    @Operation(summary = "Save a Loan Draft")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })

    @PostMapping(value = "/loan-drafts/save" ,consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> createLoanDraft(@Valid @RequestHeader(value = "accessToken") String token,
                                                                                       @RequestBody RequestBodyWrapperDraftDto request, BindingResult result){
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        if (result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        return ResponseEntity.ok(loanService.createLoanDraft(request, token, httpServletRequest));
    }

    @Operation(summary = "Request for loan approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/confirm-approval/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> confirmApproval(@PathVariable UUID loanId,
                                                                                       @RequestHeader(value = "accessToken") String token,
                                                                                       @RequestBody LoanCheckerRequestDto request){
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return ResponseEntity.ok(loanService.approveLoan(loanId,request, httpServletRequest));
    }

    @Operation(summary = "Request for loan approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/request-approval/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> requestApproval(@PathVariable UUID loanId, @RequestHeader(value = "accessToken") String token,
                                                                           @RequestParam("userId") UUID userId,
                                                                           @RequestParam("username") String username){
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return ResponseEntity.ok(loanService.requestLoanApproval(loanId, populateUserDetails(userId,username,loanId), httpServletRequest));
    }

    @Operation(summary = "Update loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> update(@Valid @PathVariable UUID loanId, @RequestHeader(value = "accessToken") String token,
                                                                  @RequestBody RequestBodyWrapperDto request, BindingResult result){
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        return ResponseEntity.ok(loanService.updateLoan(loanId, request, token, httpServletRequest));
    }
    @Operation(summary = "Delete loan by ID", description = "Deletes a loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Loan deleted successfully", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "404", description = "Loan not found", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "500", description = "Internal server error", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @DeleteMapping(value = "/{loanId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> deleteLoan(@PathVariable("loanId") UUID loanId, @RequestHeader(value = "accessToken") String token,
                                                                     @RequestParam("userId") UUID userId,
                                                                     @RequestParam("username") String username) {
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        try {
            return ResponseEntity.ok(loanService.deleteLoan(loanId, populateUserDetails(userId,username,loanId),httpServletRequest));
        } catch (NotFoundException e) {
            throw new NotFoundException("Loan with loan id: "+loanId+" not found");
        } catch (Exception e) {
            throw new InternalErrorException("An error occurred while deleting the loan");
        }
    }
    @Operation(summary = "Filter loans", description = "This endpoint filters loans based on loanId or productId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "400",description = "Bad request", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanResponseBodyDto>>> filterLoans(
            @RequestParam(name = "loanId", required = false) UUID loanId,
            @RequestParam(name = "productId", required = false) UUID productId,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username) {
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        if (loanId == null  && productId == null){
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusCode("1");
            statusDto.setStatusDesc("Both loanId and productId cannot be empty");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto, null));
        }
        return ResponseEntity.ok(loanService.filterLoans(loanId, productId, populateUserDetails(userId,username,loanId), httpServletRequest));
    }


    @Operation(summary = "Retrieve Loans Drafts", description = "This endpoint retrieves loan saved as drafts")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "400",description = "Bad request", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/fetch-drafts/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanResponseBodyDto>>> allLoanDrafts(
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username) {
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return ResponseEntity.ok(loanService.fetchAllLoanDrafts(populateUserDetails(userId,username,null), httpServletRequest));
    }

    @Operation(summary = "Get loan drafts by creator", description = "Get loan drafts created by a specific user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/fetch-drafts/by-creator", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> getLoanDraftsByCreator(@RequestParam("userId") UUID userId,@RequestParam("username") String username,
                                                                        @RequestHeader(value = "accessToken") String token) {
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return loanService.findLoanDraftByUserId(userId, populateUserDetails(userId,username,null),httpServletRequest);
    }

    @Operation(summary = "Retrieve loan by loan ID", description = "Retrieve loan details by loan ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/retrieve-loan/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> getLoanByLoanId(@PathVariable("loanId") UUID loanId,
                                                           @RequestHeader(value = "accessToken") String token,
                                                           @RequestParam("userId") UUID userId,
                                                           @RequestParam("username") String username) {
        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        return loanService.retrieveLoanByLoanId(loanId,populateUserDetails(userId,username, loanId),httpServletRequest);
    }

    @Operation(summary = "Get all loans", description = "Retrieve a paginated list of all loans")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/requests/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoanRequests(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
            @RequestParam("username") String username,
            @RequestParam(name = "status", required = false) LoanStatus loanStatus,
            @RequestParam(name = "branch", required = false) String branch,
            @RequestParam(name = "approvalBy", required = false) ApprovalByEnum approvalBy,
            @RequestParam(name = "approver", required = false) UUID approver,
            @RequestParam(name = "initiatedBy", required = false) InitiatedByEnum initiatedBy,
            @RequestParam(name = "initiator", required = false)UUID initiator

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

        //

        return ResponseEntity.ok(loanService.getAllLoans(pageable,populateUserDetails(userId,username, null),httpServletRequest));
    }

    @GetMapping(value = "/records/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoanRecords(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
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

        return ResponseEntity.ok(loanService.getAllLoans(pageable,populateUserDetails(userId,username, null),httpServletRequest));
    }


    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader(value = "accessToken") String token,
            @RequestParam("userId") UUID userId,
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

        return ResponseEntity.ok(loanService.getAllLoans(pageable,populateUserDetails(userId,username, null),httpServletRequest));
    }

    @Operation(summary = "Get all pending loans", description = "Retrieve a paginated list of all pending loans")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/all/pending-loans", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllPendingLoans(@RequestHeader(value = "accessToken") String token,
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

        return ResponseEntity.ok(loanService.listAllPendingLoans(pageable,populateUserDetails(userId,username,null), httpServletRequest)).getBody();
    }

    
    @Operation(summary = "Generate repayment schedule", description = "Generate repayment schedule for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "generate_schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> generateRepaymentSchedule(@PathVariable("loanId") UUID loanId,
                                                                         @RequestHeader(value = "accessToken") String token,
                                                                         @RequestParam("userId") UUID userId,
                                                                         @RequestParam("username") String username){

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }

        Map<String, Object> response = new HashMap<String, Object>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, populateUserDetails(userId,username,loanId), httpServletRequest));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Filter loans by loan status", description = "Filter loans based on the specified loan status")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter-by-loan-status/{loanStatus}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> filterByLoanStatus(@PathVariable("loanStatus") LoanActivityState loanStatus,
                                                                  @RequestParam(name = "page", defaultValue = "0") int page,
                                                                  @RequestParam(name = "size", defaultValue = "50") int size,
                                                                  @RequestHeader(value = "accessToken") String token,
                                                                         @RequestParam("userId") UUID userId,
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
        Map<String, Object> response = new HashMap<String, Object>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanService.filterByLoanStatus(loanStatus, pageable, populateUserDetails(userId,username, null), httpServletRequest));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Filter loans by product ID", description = "Filter loans based on the specified product ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter-by-product-id/{productId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> filterByLoanStatus(@PathVariable("productId") UUID productId,
                                                                  @RequestHeader(value = "accessToken") String token,
                                                                  @RequestParam("userId") UUID userId,
                                                                  @RequestParam("username") String username){

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Map<String, Object> response = new HashMap<String, Object>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanService.retrieveLoanByProductId(productId, populateUserDetails(userId,username, null), httpServletRequest));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Fetch all loan statuses", description = "Retrieve all possible loan statuses")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class))
            }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content)
    })
    @GetMapping(value = "/fetch-all-loan-statuses", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> fetchAllLoanStatuses(
                                                                  @RequestHeader(value = "accessToken") String token,
                                                                  @RequestParam("userId") UUID userId,
                                                                  @RequestParam("username") String username){

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        Map<String, Object> response = new HashMap<String, Object>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanService.fetchAllLoanStatuses(populateUserDetails(userId,username, null), httpServletRequest));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Get repayment schedule list", description = "Retrieve the repayment schedule list for the loan with the specified ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "get_schedule/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getRepaymentScheduleList(@PathVariable("loanId") UUID loanId,
                                                                         @RequestHeader(value = "accessToken") String token,
                                                                         @RequestParam("userId") UUID userId,
                                                                         @RequestParam("username") String username){

        if (authTokenValidatorService.isTokenInvalid(token)){
            throw new UnAuthorizedAccess("Invalid or expired token");
        }
        
        Map<String, Object> response = new HashMap<String, Object>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        response.put("data", loanRepaymentScheduleService.getLoanRepaymentScheduleList(loanId, populateUserDetails(userId,username,loanId), httpServletRequest));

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

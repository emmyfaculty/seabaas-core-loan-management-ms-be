package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.corporate.services.CorporateLoanService;
import com.bazaratech.seabaas.dto.request.*;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFetchType;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.services.LoanService;
import com.bazaratech.seabaas.util.CommonUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;
import static com.bazaratech.seabaas.util.CommonUtil.retrieveToken;

@Tag(name = "Book-Loan", description = "Loan Booking APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans")
@Validated
public class LoanController {

    private final LoanService loanService;
    private final HttpServletRequest httpServletRequest;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final CorporateLoanService corporateLoanService;
    UserProfileDto userProfile = new UserProfileDto();
    String token = "Token";
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }
    @Autowired
    public LoanController(LoanService loanService, HttpServletRequest httpServletRequest, RetrieveUserDetailsService retrieveUserDetailsService, CorporateLoanService corporateLoanService) {
            this.loanService = loanService;
        this.httpServletRequest = httpServletRequest;
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.corporateLoanService = corporateLoanService;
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
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> create(@RequestHeader("Authorization") String authorizationHeader,
                                                                                     @Valid @RequestBody RequestBodyWrapperDto request, BindingResult result, @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (result != null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.createLoanRequest(request,token,httpServletRequest,userProfile));
        }
        return ResponseEntity.ok(loanService.createLoan(request, token, httpServletRequest,userProfile));
    }

    @Operation(summary = "Save a Loan Draft")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })

    @PostMapping(value = "/loan-drafts/save" ,consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> createLoanDraft(@RequestHeader("Authorization") String authorizationHeader,
                                                                                       @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                       @RequestBody RequestBodyWrapperDraftDto request, BindingResult result, HttpServletRequest httpServletRequest){
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if(isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.createLoanDraft(request,token,httpServletRequest,userProfile));
        }
        return ResponseEntity.ok(loanService.createLoanDraft(request, token, httpServletRequest, userProfile));
    }


    @Operation(summary = "Update loan draft")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "loan-drafts/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> updateLoanDraft(@PathVariable UUID loanId, @RequestHeader("Authorization") String authorizationHeader,
                                                                                       @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                              @RequestBody RequestBodyWrapperDraftDto request, BindingResult result, HttpServletRequest httpServletRequest){

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if (isCorporateLoan(loanType)) {
            return ResponseEntity.ok(corporateLoanService.updateLoanDraft(loanId,request,token,httpServletRequest,userProfile));
        }
        return ResponseEntity.ok(loanService.updateLoanDraft(loanId, request, token, httpServletRequest, userProfile));
    }

    @Operation(summary = "Request for loan approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/confirm-action", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> confirmAction(@RequestHeader("Authorization") String authorizationHeader,
                                                                                     @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                     HttpServletRequest httpServletRequest,
                                                                                     @RequestBody LoanCheckerRequestDto request) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.confirmLoanAction(request,httpServletRequest, token,userProfile));
        }
        return ResponseEntity.ok(loanService.confirmLoanAction(request, httpServletRequest, token, userProfile));
    }

    @Operation(summary = "Request for loan approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/request-approval/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> requestApproval(@PathVariable UUID loanId, @RequestHeader("Authorization") String authorizationHeader
            , HttpServletRequest httpServletRequest,@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.requestLoanReview(loanId,token,httpServletRequest,userProfile));
        }
        return ResponseEntity.ok(loanService.requestLoanReview(loanId, token, httpServletRequest, userProfile));
    }

    @Operation(summary = "Update loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> update(@Valid @PathVariable UUID loanId, @RequestHeader("Authorization") String authorizationHeader,
                                                                  @RequestBody RequestBodyWrapperDto request, BindingResult result
            ,@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType, HttpServletRequest httpServletRequest){

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.updateLoan(loanId,request,token,httpServletRequest,userProfile));
        }
        return ResponseEntity.ok(loanService.updateLoan(loanId, request, token, httpServletRequest, userProfile));
    }




    @Operation(summary = "Create a loan modification request for a performing loan.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "/performing-loan/modify/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> createLoanModificationRequest(@Valid @PathVariable UUID loanId, @RequestHeader("Authorization") String authorizationHeader,
                                                                                                     @RequestBody LoanModificationRequest request, BindingResult result
            , @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType, HttpServletRequest httpServletRequest){

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        return ResponseEntity.ok(loanService.requestPerformingLoanModification(loanId, request, token, httpServletRequest, userProfile));
    }


    @Operation(summary = "Review loan modification request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/request/loan-modification/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> reviewLoanModificationRequest(@RequestHeader("Authorization") String authorizationHeader,
                                                                                     @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                     HttpServletRequest httpServletRequest,
                                                                                     @RequestBody RequestReviewDto request) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanService.reviewLoanModificationRequest(request, token, httpServletRequest, userProfile));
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
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> deleteLoan(@PathVariable("loanId") UUID loanId, @RequestHeader("Authorization") String authorizationHeader
            ,@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType, HttpServletRequest httpServletRequest) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
            if (isCorporateLoan(loanType)){
                return ResponseEntity.ok(corporateLoanService.deleteLoan(loanId,token,httpServletRequest,userProfile));
            }
            return ResponseEntity.ok(loanService.deleteLoan(loanId,token, httpServletRequest, userProfile));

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
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            HttpServletRequest httpServletRequest) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (loanId == null  && productId == null){
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusCode("1");
            statusDto.setStatusDesc("Both loanId and productId cannot be empty");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto, null));
        }
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.filterLoans(loanId,token,productId,httpServletRequest,userProfile));
        }
        return ResponseEntity.ok(loanService.filterLoans(loanId,token, productId, httpServletRequest, userProfile));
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
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            HttpServletRequest httpServletRequest) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.fetchAllLoanDrafts(token,httpServletRequest,userProfile));
        }
        return ResponseEntity.ok(loanService.fetchAllLoanDrafts(token, httpServletRequest,userProfile));
    }

    @Operation(summary = "Get loan drafts by creator", description = "Get loan drafts created by a specific user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/fetch-drafts/by-creator", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> getLoanDraftsByCreator(
            @RequestParam("userId") UUID userId,@RequestHeader("Authorization") String authorizationHeader,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            HttpServletRequest httpServletRequest) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (isCorporateLoan(loanType)){
            return corporateLoanService.findLoanDraftByUserId(userId,token,httpServletRequest,userProfile);
        }
        return loanService.findLoanDraftByUserId(userId, token, httpServletRequest, userProfile);
    }

    @Operation(summary = "Retrieve loan by loan ID", description = "Retrieve loan details by loan ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/retrieve-loan/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> getLoanByLoanId(@PathVariable("loanId") UUID loanId,
                                                                       @RequestHeader("Authorization") String authorizationHeader,
                                                                       @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                       HttpServletRequest httpServletRequest) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (isCorporateLoan(loanType)){
            return corporateLoanService.retrieveLoanByLoanId(loanId,token,httpServletRequest,userProfile);
        }
        return loanService.retrieveLoanByLoanId(loanId, token,httpServletRequest,userProfile);
    }




    @Operation(summary = "Retrieve performing loan to modify by loanId", description = "Retrieve performing loan to modify by loanId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/performing-loan/modify/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> getPerformingLoanForModificationByLoanId(@PathVariable("loanId") UUID loanId,
                                                                       @RequestHeader("Authorization") String authorizationHeader,
                                                                       @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                       HttpServletRequest httpServletRequest) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return loanService.retrievePerformingForModificationByLoanId(loanId, token,httpServletRequest,userProfile);
    }


    @Operation(summary = "Retrieve loan request by request ID", description = "Retrieve loan request details by request ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/request/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> getLoanRequestByRequestId(@PathVariable("requestId") UUID requestId,
                                                                                 @RequestHeader("Authorization") String authorizationHeader,
                                                                                 @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                 HttpServletRequest httpServletRequest) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (isCorporateLoan(loanType)){
            return corporateLoanService.retrieveLoanByLoanId(requestId,token,httpServletRequest,userProfile);
        }
        return loanService.retrieveLoanRequestByRequestId(requestId, token,httpServletRequest,userProfile);
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestHeader("Authorization") String authorizationHeader,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            @RequestParam(value = "isLoanRecord", defaultValue = "true",required = false) boolean isLoanRecord,
            HttpServletRequest httpServletRequest) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.getAllLoans(CommonUtil.pageable(page,size),token,httpServletRequest, userProfile,isLoanRecord));
        }
        return ResponseEntity.ok(loanService.getAllLoans(CommonUtil.pageable(page, size),token,httpServletRequest, userProfile, isLoanRecord));
    }

    @Operation(summary = "Get all pending loans", description = "Retrieve a paginated list of all pending loans")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/all/pending-loans", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllPendingLoans(@RequestHeader("Authorization") String authorizationHeader,
                                                                                @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                HttpServletRequest httpServletRequest,
                                                                    @RequestParam(name = "page", defaultValue = "0") int page,
                                                                    @RequestParam(name = "size", defaultValue = "50") int size) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.listAllPendingLoans(CommonUtil.pageable(page,size),token,httpServletRequest,userProfile )).getBody();
        return ResponseEntity.ok(loanService.listAllPendingLoans(CommonUtil.pageable(page, size),token, httpServletRequest, userProfile)).getBody();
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
                                                                  @RequestHeader("Authorization") String authorizationHeader,
                                                                  @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                  HttpServletRequest httpServletRequest){
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data",corporateLoanService.filterByLoanStatus(loanStatus,CommonUtil.pageable(page,size),token,httpServletRequest,userProfile));
        response.put("data", loanService.filterByLoanStatus(loanStatus, CommonUtil.pageable(page, size), token, httpServletRequest, userProfile));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Get all approved loan record by account number", description = "Retrieve a paginated list of all approved loan records attached to an account number")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/fetch/{accountNumber}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchApprovedLoansByAccountNumber(@RequestHeader("Authorization") String authorizationHeader,
                                                                                               @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                               HttpServletRequest httpServletRequest,
                                                                                       @PathVariable(value = "accountNumber") @Pattern(regexp = "^\\d{10}$", message = "NUBAN account number must be 10 digits") String accountNumber,
                                                                                       @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                       @RequestParam(name = "size", defaultValue = "50") int size) {


        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.fetchActiveLoansTiedToAnAccountNumber(accountNumber, CommonUtil.pageable(page,size),httpServletRequest,token,userProfile )).getBody();
        return ResponseEntity.ok(loanService.fetchActiveLoansTiedToAnAccountNumber(accountNumber, CommonUtil.pageable(page, size),httpServletRequest, token, userProfile)).getBody();
    }


    @Operation(summary = "Get loan record by loan account number", description = "Retrieve loan record by loan account number")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/loan-account-number/{loanAccountNumber}/loan-detail", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> fetchLoanRecordByLoanAccountNumber(@RequestHeader("Authorization") String authorizationHeader,
                                                                                               HttpServletRequest httpServletRequest,
                                                                                               @PathVariable(value = "loanAccountNumber") @Pattern(regexp = "^LM\\d{10}$"
                                                                                                       , message = "Loan account number must be start with 'LM' followed by 10 digits")  String loanAccountNumber) {


        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        return ResponseEntity.ok(loanService.fetchLoansTiedToALoanAccountNumber(loanAccountNumber, httpServletRequest, token, userProfile)).getBody();
    }


    @Operation(summary = "Get all loan record by customer id", description = "Retrieve a paginated list of all loan records attached to a customer id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/customers/{customerId}/loan-details", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchApprovedLoansByAccountNumber(@RequestHeader("Authorization") String authorizationHeader,
                                                                                               @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                               @RequestParam(value = "fetchType", defaultValue = "ALL") LoanFetchType fetchType,
                                                                                               HttpServletRequest httpServletRequest,
                                                                                               @PathVariable(value = "customerId") String customerId,
                                                                                               @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                               @RequestParam(name = "size", defaultValue = "50") int size) {


        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (isCorporateLoan(loanType)){

            return ResponseEntity.ok(corporateLoanService.fetchLoansTiedToACustomerId(customerId.trim(), CommonUtil.pageable(page,size),httpServletRequest,token,userProfile , fetchType)).getBody();
        }

        return ResponseEntity.ok(loanService.fetchLoansTiedToACustomerId(customerId.trim(), CommonUtil.pageable(page, size),httpServletRequest, token, userProfile, fetchType)).getBody();
    }

    @Operation(summary = "Loan product name and loan ID suggestions", description = "Fetch loan product name and loan id suggestion tied to a customer account name or account number")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping("/search/loan-suggestions/{customerNameOrAccountNumber}")
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanSuggestionDto>>> searchLoanByCustomerNameOrAcctNo(@PathVariable(name = "customerNameOrAccountNumber")
                                                                                                            String customerNameOrAccountNumber,
                                                                                                            @RequestHeader("Authorization") String authorizationHeader,
                                                                                                            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                                            HttpServletRequest httpServletRequest,
                                                                                                            @RequestParam(value = "isLoanRecord", defaultValue = "true", required = false) boolean isLoanRecord) {
        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.fetchLoanSuggestionByCustomerNameOrAccountNumber(customerNameOrAccountNumber, isLoanRecord, userProfile, httpServletRequest));
        return ResponseEntity.ok(loanService.fetchLoanSuggestionByCustomerNameOrAccountNumber(customerNameOrAccountNumber, isLoanRecord, userProfile, httpServletRequest));
    }

    @Operation(summary = "Filter loans by product ID", description = "Filter loans based on the specified product ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter-by-product-id/{productId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> filterByLoanStatus(@PathVariable("productId") UUID productId,
                                                                  @RequestHeader("Authorization") String authorizationHeader,
                                                                  @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                  HttpServletRequest httpServletRequest){

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data",corporateLoanService.retrieveLoanByProductId(productId,token,httpServletRequest,userProfile));
        response.put("data", loanService.retrieveLoanByProductId(productId,token, httpServletRequest, userProfile));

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
    public ResponseEntity<Map<String, Object>> fetchAllLoanStatuses(@RequestHeader("Authorization") String authorizationHeader,
                                                                    @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                    HttpServletRequest httpServletRequest){

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data",corporateLoanService.fetchAllLoanStatuses(token,httpServletRequest,userProfile ));
        response.put("data", loanService.fetchAllLoanStatuses(token, httpServletRequest,userProfile));

        return ResponseEntity.ok(response);
    }



    @Operation(summary = "Reroute Loans", description = "Reroute Loan API")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "reroute/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> rerouteLoans(@PathVariable("loanId") UUID loanId,
                                                                                    @RequestHeader("Authorization") String authorizationHeader,
                                                                                    @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                    HttpServletRequest httpServletRequest, @RequestBody RequestBodyWrapperLoanRoutingDto request){

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);
        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.routingLoans(request,loanId,token,httpServletRequest,userProfile));
        return ResponseEntity.ok(loanService.routingLoans(request,loanId, token, httpServletRequest, userProfile));
    }

    @Operation(summary = "Update loan relationship officer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "modify-relationship-officer/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseStatusDto> updateRelationshipOfficer(@PathVariable("loanId") UUID loanId, @RequestHeader("Authorization") String authorizationHeader,
                                                                              @RequestBody UpdateLoanRelationshipOfficerRequestDto request) {

        token = retrieveToken(authorizationHeader);
        userProfile = CommonUtil.getUserDetails(retrieveUserDetailsService, token);

        CommonUtil.validateThatUserHasTheLoanAuthorizerAuthority(userProfile);

        ResponseStatusDto statusDto = new ResponseStatusDto();

        Boolean result = loanService.updateLoanRelationshipOfficer(request, loanId);

        if (result) {
            statusDto.setStatusDesc("Success");
            statusDto.setStatusCode("0");

        } else {
            statusDto.setStatusDesc("Loan not found");
            statusDto.setStatusCode("-1");
        }

        return ResponseEntity.ok(statusDto);

    }
}

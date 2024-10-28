package com.bazaratech.seabaas.controller;

import com.bazaratech.seabaas.corporate.services.CorporateLoanService;
import com.bazaratech.seabaas.dto.request.*;
import com.bazaratech.seabaas.dto.request.LoanContractResponseBodyDto;
import com.bazaratech.seabaas.dto.response.*;
import com.bazaratech.seabaas.duplicate.prevention.DuplicatePrevention;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanFetchType;
import com.bazaratech.seabaas.enums.LoanTypesEnum;
import com.bazaratech.seabaas.services.LoanService;
import com.bazaratech.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.bazaratech.seabaas.util.CommonUtil.isCorporateLoan;

@Tag(name = "Book-Loan", description = "Loan Booking APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans")
@Validated
public class LoanController {

    private final LoanService loanService;
    private final CorporateLoanService corporateLoanService;

    private final CommonUtil commonUtil;
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }
    @Autowired
    public LoanController(LoanService loanService, CorporateLoanService corporateLoanService, CommonUtil commonUtil) {
            this.loanService = loanService;
            this.corporateLoanService = corporateLoanService;
            this.commonUtil = commonUtil;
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
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> create(@Valid @RequestBody RequestBodyWrapperDto request,
                                                                              BindingResult result, @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        if (result != null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.createLoanRequest(request));
        }
        return ResponseEntity.ok(loanService.createLoan(request));
    }

    @Operation(summary = "Save a Loan Draft")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })

    @PostMapping(value = "/loan-drafts/save" ,consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> createLoanDraft(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                       @RequestBody RequestBodyWrapperDraftDto request, BindingResult result){

        if (result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if(isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.createLoanDraft(request));
        }
        return ResponseEntity.ok(loanService.createLoanDraft(request));
    }


    @Operation(summary = "Update loan draft")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "loan-drafts/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> updateLoanDraft(@PathVariable UUID loanId, @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                              @RequestBody RequestBodyWrapperDraftDto request, BindingResult result){

        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if (isCorporateLoan(loanType)) {
            return ResponseEntity.ok(corporateLoanService.updateLoanDraft(loanId,request));
        }
        return ResponseEntity.ok(loanService.updateLoanDraft(loanId, request));
    }

    @Operation(summary = "Request for loan approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @DuplicatePrevention
    @PostMapping(value = "/confirm-action", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> confirmAction(@RequestBody LoanCheckerRequestDto request,
                 @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {
        ResponseBodyWrapperDto<LoanResponseBodyDto> loanResponseBodyDtoResponseBodyWrapperDto = null;

        if (isCorporateLoan(loanType)){
            loanResponseBodyDtoResponseBodyWrapperDto = corporateLoanService.confirmLoanAction(request);

        } else {

            loanResponseBodyDtoResponseBodyWrapperDto = loanService.confirmLoanAction(request);
        }


        return ResponseEntity.ok(loanResponseBodyDtoResponseBodyWrapperDto);
    }

    @Operation(summary = "Request for loan approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/request-approval/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> requestApproval(@PathVariable UUID loanId,
                       @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.requestLoanReview(loanId));
        }
        return ResponseEntity.ok(loanService.requestLoanReview(loanId));
    }

    @Operation(summary = "Update loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> update(@Valid @PathVariable UUID loanId,
             @RequestBody RequestBodyWrapperDto request, BindingResult result,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.updateLoan(loanId,request));
        }
        return ResponseEntity.ok(loanService.updateLoan(loanId, request));
    }

    @Operation(summary = "Add a Disbursement Tranche to a Loan or Loan Request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/tranche-addition",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @DuplicatePrevention(cacheKey = "loanId")
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> addTrancheToLoan(@RequestBody TrancheRequest trancheRequest, BindingResult result,
                                                                                        HttpServletRequest httpServletRequest) throws JsonProcessingException {
        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        return ResponseEntity.ok(corporateLoanService.adHocTrancheAdditionToLoan(trancheRequest));
    }

    @Operation(summary = "Retrieve performing loan to modify by loanId", description = "Retrieve performing loan to modify by loanId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/performing-loan/modify/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> getPerformingLoanForModificationByLoanId(@PathVariable("loanId") UUID loanId,
                                                                                                @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {

        return loanService.retrievePerformingForModificationByLoanId(loanId);
    }

    @Operation(summary = "Request for adhoc tranch approval")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/tranch-approval-action", produces = MediaType.APPLICATION_JSON_VALUE)
    @DuplicatePrevention(cacheKey = "tranchRequestId")
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> adhocTranchApprovalAction(@RequestBody TranchCheckerRequestDto request) {
        return ResponseEntity.ok(corporateLoanService.confirmTranchAdditionApprovalAction(request));
    }

    @Operation(summary = "Fetch all tranches by loanId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = { @Content(schema = @Schema(implementation = ResponseBodyWrapperDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema())}),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema())})})
    @GetMapping(value = "/{loanId}/tranches", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<DisbursementTrancheResponseDto>> getAllTranchesByLoanId(@NotNull @PathVariable("loanId") UUID loanId,
                                                                            @RequestParam(value = "isRequest") boolean isRequest) {
        return ResponseEntity.ok(corporateLoanService.getAllTranchesByLoanId(loanId, isRequest));
    }

    @Operation(summary = "Fetch all Loans by productId")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = { @Content(schema = @Schema(implementation = ResponseBodyWrapperDto.class), mediaType = MediaType.APPLICATION_JSON_VALUE)}),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema())}),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema())})})
    @GetMapping(value = "/{productId}/{primaryAccountNo}/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanResponseBodyDto>>> getAllLoansByProductId(@NotNull @PathVariable("productId") UUID productId,
                                                                                                    @NotNull @PathVariable("primaryAccountNo") String primaryAccountNo) {
        return ResponseEntity.ok(corporateLoanService.getAllLoansByProductId(productId, primaryAccountNo));
    }

    @Operation(summary = "Create a loan modification request for a performing loan.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "/performing-loan/modify/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> createLoanModificationRequest( @PathVariable UUID loanId,
                                                                                                      @Valid @RequestBody LoanModificationRequest request, BindingResult result
            , @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        if (result !=null && result.hasErrors()) {
            // Handle validation errors
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc(String.valueOf(result.getAllErrors().get(0).getDefaultMessage()));
            statusDto.setStatusCode("1");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto,null));
        }
        return ResponseEntity.ok(loanService.requestPerformingLoanModification(loanId, request));
    }

    @Operation(summary = "Review loan modification request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/request/loan-modification/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> reviewLoanModificationRequest(
                                                                                     @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                     @RequestBody RequestReviewDto request) {

        return ResponseEntity.ok(loanService.reviewLoanModificationRequest(request));
    }


    @Operation(summary = "Request a loan write-off")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "/request/write-off/{loanId}",produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> createLoanWriteOffRequest(@PathVariable UUID loanId,
                                                                                                 @RequestBody @Valid WriteOffLoanRequestDto request){

        return ResponseEntity.ok(loanService.requestLoanWriteOff(loanId, request));
    }


    @Operation(summary = "Review loan write-off request")
    @ApiResponses({
            @ApiResponse(responseCode = "200", content = {
                    @Content(schema = @Schema(implementation = RequestBodyWrapperDto.class), mediaType = "application/json") }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) }),
            @ApiResponse(responseCode = "500", content = { @Content(schema = @Schema()) }) })
    @PostMapping(value = "/request/write-off/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> reviewWriteOffRequest(@RequestBody RequestReviewDto request) {
        return ResponseEntity.ok(loanService.reviewLoanWriteOffRequest(request));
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
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> deleteLoan(@PathVariable("loanId") UUID loanId,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.deleteLoan(loanId));
        }
        return ResponseEntity.ok(loanService.deleteLoan(loanId));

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
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {

        if (loanId == null  && productId == null){
            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusCode("1");
            statusDto.setStatusDesc("Both loanId and productId cannot be empty");
            return ResponseEntity.badRequest().body(new ResponseBodyWrapperDto<>(statusDto, null));
        }
        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.filterLoans(loanId, productId));
        }
        return ResponseEntity.ok(loanService.filterLoans(loanId, productId));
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
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {

        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.fetchAllLoanDrafts());
        }
        return ResponseEntity.ok(loanService.fetchAllLoanDrafts());
    }

    @Operation(summary = "Get loan drafts by creator", description = "Get loan drafts created by a specific user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/fetch-drafts/by-creator", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> getLoanDraftsByCreator(
            @RequestParam("userId") UUID userId,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {

        if (isCorporateLoan(loanType)){
            return corporateLoanService.findLoanDraftByUserId(userId);
        }
        return loanService.findLoanDraftByUserId(userId);
    }

    @Operation(summary = "Retrieve loan by loan ID", description = "Retrieve loan details by loan ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/retrieve-loan/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> getLoanByLoanId(@PathVariable("loanId") UUID loanId,
                                                                       @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {


        if (isCorporateLoan(loanType)){
            return corporateLoanService.retrieveLoanByLoanId(loanId);
        }
        return loanService.retrieveLoanByLoanId(loanId);
    }

    @Operation(summary = "Retrieve loan request by request ID", description = "Retrieve loan request details by request ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/request/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> getLoanRequestByRequestId(@PathVariable("requestId") UUID requestId,
                                                                                 @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {

        if (isCorporateLoan(loanType)){
            return corporateLoanService.retrieveLoanByLoanId(requestId);
        }
        return loanService.retrieveLoanRequestByRequestId(requestId);
    }

    @GetMapping(value = "/all", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanResponseBodyDto>>> getAllLoans(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
            @RequestParam(value = "isLoanRecord", defaultValue = "true",required = false) boolean isLoanRecord) {

        if (isCorporateLoan(loanType)){
            return ResponseEntity.ok(corporateLoanService.getAllLoans(CommonUtil.pageable(page,size), isLoanRecord));
        }
        return ResponseEntity.ok(loanService.getAllLoans(CommonUtil.pageable(page, size), isLoanRecord));
    }

    @Operation(summary = "Get all pending loans", description = "Retrieve a paginated list of all pending loans")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/all/pending-loans", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllPendingLoans(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                    @RequestParam(name = "page", defaultValue = "0") int page,
                                                                    @RequestParam(name = "size", defaultValue = "50") int size) {

        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.listAllPendingLoans(CommonUtil.pageable(page,size))).getBody();
        return ResponseEntity.ok(loanService.listAllPendingLoans(CommonUtil.pageable(page, size))).getBody();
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
                                                                  @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data",corporateLoanService.filterByLoanStatus(loanStatus,CommonUtil.pageable(page,size)));
        response.put("data", loanService.filterByLoanStatus(loanStatus, CommonUtil.pageable(page, size)));

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Get all approved loan record by account number", description = "Retrieve a paginated list of all approved loan records attached to an account number")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/fetch/{accountNumber}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchApprovedLoansByAccountNumber(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                               @PathVariable(value = "accountNumber") @Pattern(regexp = "\\b\\d{10,}\\b", message = "Account number must be at least 10 digits") String accountNumber,
                                                                                       @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                       @RequestParam(name = "size", defaultValue = "50") int size) {


        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.fetchActiveLoansTiedToAnAccountNumber(accountNumber, CommonUtil.pageable(page,size))).getBody();
        return ResponseEntity.ok(loanService.fetchActiveLoansTiedToAnAccountNumber(accountNumber, CommonUtil.pageable(page, size))).getBody();
    }


    @Operation(summary = "Get loan record by loan account number", description = "Retrieve loan record by loan account number")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/loan-account-number/{loanAccountNumber}/loan-detail", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> fetchLoanRecordByLoanAccountNumber(@PathVariable(value = "loanAccountNumber") @Pattern(regexp = "^LM\\d{10}$"
                                                                                                       , message = "Loan account number must be start with 'LM' followed by 10 digits")  String loanAccountNumber) {


        return ResponseEntity.ok(loanService.fetchLoansTiedToALoanAccountNumber(loanAccountNumber)).getBody();
    }


    @Operation(summary = "Get all loan record by customer id", description = "Retrieve a paginated list of all loan records attached to a customer id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/customers/{customerId}/loan-details", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchApprovedLoansByAccountNumber(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                               @RequestParam(value = "fetchType", defaultValue = "ALL") LoanFetchType fetchType,
                                                                                               @PathVariable(value = "customerId") String customerId,
                                                                                               @RequestParam(name = "page", defaultValue = "0") int page,
                                                                                               @RequestParam(name = "size", defaultValue = "50") int size) {

        if (isCorporateLoan(loanType)){

            return ResponseEntity.ok(corporateLoanService.fetchLoansTiedToACustomerId(customerId.trim(), CommonUtil.pageable(page,size), fetchType)).getBody();
        }

        return ResponseEntity.ok(loanService.fetchLoansTiedToACustomerId(customerId.trim(), CommonUtil.pageable(page, size), fetchType)).getBody();
    }

    @Operation(summary = "Loan product name and loan ID suggestions", description = "Fetch loan product name and loan id suggestion tied to a customer account name or account number")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping("/search/loan-suggestions/{loanAccountOrAccountNumber}")
    public ResponseEntity<ResponseBodyWrapperDto<List<LoanSuggestionDto>>> searchLoanByLoanAccountOrAcctNo(@PathVariable(name = "loanAccountOrAccountNumber")
                                                                                                            String loanAccountOrAccountNumber,
                                                                                                           @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                                           @RequestParam(value = "isLoanRecord", defaultValue = "true", required = false) boolean isLoanRecord) {

        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.fetchLoanSuggestionByLoanAccountOrAccountNumber(loanAccountOrAccountNumber, isLoanRecord));
        return ResponseEntity.ok(loanService.fetchLoanSuggestionByLoanAccountOrAccountNumber(loanAccountOrAccountNumber, isLoanRecord));
    }

    @Operation(summary = "Filter loans by product ID", description = "Filter loans based on the specified product ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/filter-by-product-id/{productId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> filterByLoanStatus(@PathVariable("productId") UUID productId,
                                                                  @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data",corporateLoanService.retrieveLoanByProductId(productId));
        response.put("data", loanService.retrieveLoanByProductId(productId));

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
    public ResponseEntity<Map<String, Object>> fetchAllLoanStatuses(@RequestParam(value = "loanType", required = false) LoanTypesEnum loanType){

        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success");
        if (isCorporateLoan(loanType))
            response.put("data",corporateLoanService.fetchAllLoanStatuses());
        response.put("data", loanService.fetchAllLoanStatuses());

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
                                                                                    @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType,
                                                                                    @RequestBody RequestBodyWrapperLoanRoutingDto request){

        if (isCorporateLoan(loanType))
            return ResponseEntity.ok(corporateLoanService.routingLoans(request,loanId));
        return ResponseEntity.ok(loanService.routingLoans(request,loanId));
    }

    @Operation(summary = "Update loan relationship officer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })


    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('AUTHORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS') or " +
            "hasAuthority('AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS')")
    @PutMapping(value = "modify-relationship-officer/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseStatusDto> updateRelationshipOfficer(@PathVariable("loanId") UUID loanId,
                                                                              @RequestBody UpdateLoanRelationshipOfficerRequestDto request) {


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

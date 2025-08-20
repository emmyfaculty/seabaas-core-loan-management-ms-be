package co.peerless.seabaas.controller;

import co.peerless.seabaas.corporate.services.CorporateLoanService;
import co.peerless.seabaas.dto.request.LoanCheckerRequestDto;
import co.peerless.seabaas.dto.request.LoanModificationRequest;
import co.peerless.seabaas.dto.request.LoanPenalInterestRateDto;
import co.peerless.seabaas.dto.request.RepaymentRequestDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDraftDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperLoanRoutingDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.request.TranchCheckerRequestDto;
import co.peerless.seabaas.dto.request.TrancheRequest;
import co.peerless.seabaas.dto.request.UpdateLoanRelationshipOfficerRequestDto;
import co.peerless.seabaas.dto.request.WriteOffLoanRequestDto;
import co.peerless.seabaas.dto.response.DisbursementTrancheResponseDto;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.LoanSuggestionDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.dto.response.UniqueIdentifierResponseDto;
import co.peerless.seabaas.duplicate.prevention.DuplicatePrevention;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanFetchType;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.services.LoanService;
import co.peerless.seabaas.services.RepaymentDetailsService;
import co.peerless.seabaas.util.CommonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static co.peerless.seabaas.util.CommonUtil.isCorporateLoan;

/**
 * Defines the Loan Booking APIs
 */
@Tag(name = "Book-Loan", description = "Loan Booking APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans")
@Validated
@Slf4j
public class LoanController {

    private final LoanService loanService;
    private final CorporateLoanService corporateLoanService;
    private final RepaymentDetailsService repaymentDetailsService;

    private final CommonUtil commonUtil;
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }
    @Autowired
    public LoanController(LoanService loanService, CorporateLoanService corporateLoanService, CommonUtil commonUtil,
                          RepaymentDetailsService repaymentDetailsService) {
            this.loanService = loanService;
            this.corporateLoanService = corporateLoanService;
            this.commonUtil = commonUtil;
            this.repaymentDetailsService = repaymentDetailsService;
    }

    /**
     * Defines endpoint for booking loans
     * @param request - The payload containing the loan details of the request to be booked.
     * @param loanType - The type of loan being booking. For example, CORPORATE OR INDIVIDUAL
     * @return - Loan response
     */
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
            log.info("loan creation endpoint for corporate loan in controller");
            return ResponseEntity.ok(corporateLoanService.createLoanRequest(request));
        }
        log.info("loan creation endpoint for individual loan in controller");
        return ResponseEntity.ok(loanService.createLoan(request));
    }

    /**
     * Defines endpoint for saving loan draft
     * @param request - The payload containing the loan draft details.
     * @param loanType - The type of loan being booking. For example, CORPORATE OR INDIVIDUAL
     * @return - Draft response
     */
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

    /**
     * Defines an endpoint for updating a loan draft by loan Id
     * @param loanId - The ID of the loan draft to be updated.
     * @param loanType - The type of loan being booking. For example, CORPORATE OR INDIVIDUAL
     * @param request - The payload of the loan draft.
     * @return - Updated loan draft response
     */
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

    /**
     * Defines endpoint for loan approval.
     * @param request - LoanCheckerRequest payload containing the approval status e.g. IN_ISSUE, APPROVED etc
     * @param loanType - The type of loan. For example, CORPORATE OR INDIVIDUAL
     * @return Update Loan response
     */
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
            log.info("Confirm creation endpoint for corporate loan in controller");
            loanResponseBodyDtoResponseBodyWrapperDto = corporateLoanService.confirmLoanAction(request);

        } else {
            log.info("Confirm creation endpoint for individual loan in controller");
            loanResponseBodyDtoResponseBodyWrapperDto = loanService.confirmLoanAction(request);
        }


        return ResponseEntity.ok(loanResponseBodyDtoResponseBodyWrapperDto);
    }

    /**
     * Defines endpoint for requesting for loan approval. If the reviewer is a super admin, the loan get approved and disbursed, otherwise the loan status is updated to IN_REVIEW
     * @param loanId - Loan Id
     * @param loanType - The type of loan. For example, CORPORATE OR INDIVIDUAL
     * @return Update Loan response
     */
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
            log.info("Request approval endpoint for corporate loan in controller");
            return ResponseEntity.ok(corporateLoanService.requestLoanReview(loanId));
        }
        log.info("Request approval endpoint for Individual loan in controller");
        return ResponseEntity.ok(loanService.requestLoanReview(loanId));
    }

    /**
     * Defines endpoint for updating loan
     * @param request - LoanCheckerRequest payload containing the approval status e.g. IN_ISSUE, APPROVED etc
     * @param loanType - The type of loan. For example, CORPORATE OR INDIVIDUAL
     * @return Update Loan response
     */
    /**
     * Defines endpoint for update a loan
     * @param loanId - Loan Id
     * @param request - Loan payload
     * @param loanType -  The type of loan. For example, CORPORATE OR INDIVIDUAL
     * @return
     */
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

    /**
     * Defines an endpoint for adding a disbursement tranch to an existing corporate loan
     * @param trancheRequest - tranch payload
     * @param result
     * @param httpServletRequest
     * @return - The response of the new added tranch
     * @throws JsonProcessingException
     */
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

    /**
     * Defines endpoint for tranch approval
     * @param request - TranchCheckerRequest payload containing the approvers information and the approval action.
     * @return
     */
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

    /**
     * Defines an endpoint to fetch all tranches booked under a certain loan.
     * @param loanId - The ID of the loan
     * @param isRequest - True if the loan Id provided is a request otherwise false if its a loan record.
     * @return - List of all tranches
     */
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

    /**
     * Fetches all loans associated with a specific product ID and primary account number.
     * This endpoint returns a list of loans for the given product ID and primary account number.
     * The response body will contain the loan data wrapped in a {@link ResponseBodyWrapperDto}.*
     * @param productId The product ID associated with the loans to be fetched.
     * @param primaryAccountNo The primary account number associated with the loans to be fetched.
     * @return A {@link ResponseEntity} containing the list of loans wrapped in a {@link ResponseBodyWrapperDto} in JSON format.
     * @see ResponseBodyWrapperDto
     * @see MediaType#APPLICATION_JSON_VALUE
     **/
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

    /**
     * Creates a loan modification request for a performing loan.
     * This endpoint allows users to submit a modification request for an existing performing loan. The request
     * includes the loan ID and modification details such as changes to the loan's terms or other attributes.
     * The response returns a status indicating whether the loan modification was successfully created.
     *
     * @param loanId The unique identifier of the loan to be modified.
     * @param request The details of the loan modification request, provided as a JSON body.
     * @param loanType An optional query parameter specifying the type of loan. Defaults to `null`.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps the result of the
     *         operation. This will include a {@link LoanResponseBodyDto} if the modification was successful.
     * @see ResponseBodyWrapperDto
     * @see LoanResponseBodyDto
     * @see LoanTypesEnum
     **/
    @Operation(summary = "Create a loan modification request for a performing loan.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PutMapping(value = "/performing-loan/modify/{loanId}",consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanResponseBodyDto>> createLoanModificationRequest(@PathVariable UUID loanId,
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

    /**
     * Reviews a loan modification request.
     * This endpoint allows users to review a loan modification request. The user can specify the type of loan being reviewed
     * via the `loanType` query parameter.
     *
     * @param loanType An optional query parameter specifying the type of loan being reviewed. Defaults to `null` if not provided.
     * @param request The details of the loan modification request to be reviewed, provided as a JSON body.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps the result of the review operation.
     *         The response will include a {@link LoanResponseBodyDto} containing details of the review outcome.
     *
     * @see RequestBodyWrapperDto
     * @see LoanResponseBodyDto
     * @see LoanTypesEnum
     **/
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

    /**
     * Requests a loan write-off for the specified loan.
     * This endpoint allows the user to submit a request for the write-off of an existing loan. The loan ID must be
     * provided in the path, and the details of the write-off request are supplied in the body of the request.
     * Upon successful processing, the endpoint will return a response indicating whether the write-off request was
     * successfully submitted
     * @param loanId The unique identifier of the loan to be written off. Provided as a path variable in the URL.
     * @param request The details of the loan write-off request, provided in the body of the request.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps the result of the
     *         write-off request. The response body will include a {@link LoanResponseBodyDto} with the details of the
     *         write-off operation.
     * @see ResponseBodyWrapperDto
     * @see LoanResponseBodyDto
     * @see WriteOffLoanRequestDto
     **/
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

    /**
     * Reviews a loan write-off request.
     * This endpoint allows users to review a loan write-off request by submitting the details of the request
     * in the body. The response will indicate the outcome of the review process.
     *
     * @param request The details of the loan write-off request, provided in the body of the request.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps the result of the
     *         review operation. The response body will include a {@link LoanResponseBodyDto} with the details of the
     *         review outcome.
     * @see ResponseBodyWrapperDto
     * @see LoanResponseBodyDto
     * @see RequestReviewDto
     **/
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

    /**
     * Deletes a loan with the specified loan ID.
     * This endpoint allows users to delete an existing loan identified by its loan ID. An optional query parameter
     * can be provided to specify the loan type. If the loan is successfully deleted, a confirmation response is returned.
     *
     * @param loanId The unique identifier of the loan to be deleted. This is provided as a path variable in the URL.
     * @param loanType An optional query parameter specifying the type of the loan to be deleted. Defaults to `null` if not provided.
     *
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with the result of the operation.
     *         This will include a {@link LoanResponseBodyDto} if the operation is successful.
     *
     * @see ResponseBodyWrapperDto
     * @see LoanResponseBodyDto
     * @see LoanTypesEnum
     **/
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

    @Operation(summary = "Get all active loan records", description = "Retrieve a paginated list of active  loan records with optional filtering")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseBodyWrapperDto.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/active-loans", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseBodyWrapperDto<Page<LoanModel>> fetchAllActiveLoans(
            @RequestParam(value = "fetchType", defaultValue = "ALL") LoanFetchType fetchType,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size) {

        return ResponseEntity.ok(loanService.fetchAllActiveLoans(fetchType, CommonUtil.pageable(page, size))).getBody();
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


    @Operation(summary = "Single loan penal interest rate update", description = "Pass in a loanAccount and penalInterestRate and update the loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/single/penal-interest-rate/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> processSingleLoanInterestRateRequest(@RequestBody LoanPenalInterestRateDto loanInterestRateDto) {
        return ResponseEntity.ok(loanService.updateSinglePenalInterestRate(loanInterestRateDto));
    }

    /**
     * Defines an endpoint to review interest rate change using requestReviewDto .
     *
     * This endpoint allows a maker to approve an interest rate change request
     * .
     *
     * @param requestReviewDto is of type LoanInterestRateDto .
     *
     * @return A {@link ResponseEntity} containing a {@link RequestReviewDto} as the response body.
     **/
    @Operation(summary = "Single loan interest rate update", description = "Receives the request of the loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PostMapping(value = "/single/penal-interest-rate/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> processSingleLoanInterestRateReview(@RequestBody RequestReviewDto requestReviewDto) {

        return ResponseEntity.ok(loanService.reviewSinglePenalInterestRate(requestReviewDto));
    }

    /**
     * Defines an endpoint to get unique identifies for loans .
     *
     * @return A {@link ResponseEntity} containing a {@link UniqueIdentifierResponseDto} as the response body.
     **/
    @Operation(summary = "Get all unique identifiers", description = "Retrieves all unique identifiers from the database")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/unique-identifiers", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<UniqueIdentifierResponseDto>> getAlleUniqueIdentifiers() {
        return ResponseEntity.ok(loanService.getAllUniqueIdentifiers());

    }

    @PostMapping(value = "/repayment-details", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> loanRepaymentExternalCall(@Valid @RequestBody RepaymentRequestDto repaymentRequestDto) {
        return ResponseEntity.ok(repaymentDetailsService.processLoanRepayment(repaymentRequestDto));
    }


}

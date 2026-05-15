package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.BulkLiquidationSearchCriteria;
import co.peerless.seabaas.dto.request.BulkLoanReviewRequest;
import co.peerless.seabaas.dto.request.LoanLiquidationRequestDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.request.BulkLoanApprovalRequest;
import co.peerless.seabaas.dto.response.BulkLiquidationBatchResponse;
import co.peerless.seabaas.dto.response.BulkLiquidationDeleteResponse;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.duplicate.prevention.DuplicatePrevention;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.services.BulkLoanLiquidationService;
import co.peerless.seabaas.services.LoanLiquidationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Defines APIs for Loan Liquidation
 */
@Tag(name = "Loan-Liquidation", description = "Loan Liquidation APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loan-liquidation")
@Validated
public class LoanLiquidationController {

    private final LoanLiquidationService loanLiquidationService;
    private final BulkLoanLiquidationService bulkLoanLiquidationService;
    private final RetrieveUserDetailsService retrieveUserDetailsService;
    private final HttpServletRequest httpServletRequest;


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }

    @Autowired
    public LoanLiquidationController(LoanLiquidationService loanLiquidationService,
                                     BulkLoanLiquidationService bulkLoanLiquidationService,
                                     RetrieveUserDetailsService retrieveUserDetailsService,
                                     HttpServletRequest httpServletRequest) {
        this.retrieveUserDetailsService = retrieveUserDetailsService;
        this.httpServletRequest = httpServletRequest;
        this.loanLiquidationService = loanLiquidationService;
        this.bulkLoanLiquidationService = bulkLoanLiquidationService;

    }

    /**
     * Defines endpoint that handles the request for a full loan liquidation for a customer.
     * This endpoint allows a customer to initiate a full liquidation of their loan.
     * A successful request will return a response containing details of the liquidation request.
     *
     * @param loanLiquidationRequestDto The details of the loan liquidation request,
     *                                  including the customer information and loan details.
     *                                  The object must be validated before processing.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that holds a
     *         string message or status indicating the result of the liquidation request.
     **/
    @Operation(summary = "Request loan full liquidation", description = "Request loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "full-liquidation/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> requestFullLoanLiquidation(@RequestBody @Valid LoanLiquidationRequestDto loanLiquidationRequestDto){

        return ResponseEntity.ok(loanLiquidationService.requestFullLoanLiquidation(loanLiquidationRequestDto));
    }

    /**
     * Defines an endpoint that handle the request for a partial loan liquidation for a customer.
     * This endpoint allows a customer to request the partial liquidation of their loan.
     * The request should include details about the partial liquidation amount and the customer
     * information, and the system will process the request accordingly.
     * A successful request will return a response confirming the status of the liquidation request.
     *
     * @param loanLiquidationRequestDto The details of the partial loan liquidation request.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a
     *         string message or status indicating the outcome of the liquidation request.
     **/
    @Operation(summary = "Request partial loan liquidation", description = "Request to partially liquidate a customer's loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @PostMapping(value = "partial-liquidation/request", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> requestLoanPartialLiquidation(@RequestBody @Valid LoanLiquidationRequestDto loanLiquidationRequestDto){


        return ResponseEntity.ok(loanLiquidationService.requestPartialLoanLiquidation(loanLiquidationRequestDto));
    }

    /**
     * Defines an endpoint that handles the review of a full loan liquidation request for a customer.
     * This endpoint allows the system to process and review a full loan liquidation request.
     * A successful review will return a confirmation response containing relevant information about the review status.
     *
     * @param requestReviewDto The details of the loan liquidation review request,
     *                         including information required to process the review, such as the request ID
     *                         review status and comment. The request body must be validated
     *                         before processing.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that holds a
     *         string message or status indicating the outcome of the review operation.
     **/
    @Operation(summary = "review loan full liquidation", description = "review loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @DuplicatePrevention
    @PostMapping(value = "full-liquidation/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> reviewFullLoanLiquidation(@RequestBody @Valid RequestReviewDto requestReviewDto){

        return ResponseEntity.ok(loanLiquidationService.reviewFullLoanLiquidation(requestReviewDto));
    }

    /**
     * Defines an endpoint that handles the review of a partial loan liquidation request for a customer.
     * This endpoint allows the system to process and review a partial loan liquidation request.
     * The request typically includes information necessary for reviewing the partial liquidation,such as the request ID
     * review status and comment.
     *
     * A successful review will return a confirmation response containing relevant information about the review status.
     *
     * @param requestReviewDto The details of the partial loan liquidation review request.
     *                         The request body must be validated before processing.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} with a
     *         string message or status indicating the outcome of the review operation.
     **/
    @Operation(summary = "review loan partial liquidation", description = "review loan full liquidation for a customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @DuplicatePrevention
    @PostMapping(value = "partial-liquidation/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> reviewLoanPartialLiquidation(@RequestBody @Valid RequestReviewDto requestReviewDto){

        return ResponseEntity.ok(loanLiquidationService.reviewPartialLoanLiquidation(requestReviewDto));
    }

    /**
     * Defines an endpoint that fetches all loan liquidation requests.
     * This endpoint retrieves a paginated list of all loan liquidation requests, allowing for easy navigation through the data.
     * The list includes both full and partial loan liquidation requests and may be filtered or paginated as needed.
     *
     * A successful request returns a paginated list of loan liquidation requests, along with the total count and pagination information.
     *
     * @param page The page number to fetch (zero-based index). Defaults to 0 if not specified.
     * @param size The number of records per page. If not provided, the server will use the default value of 50.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps a {@link Page} of {@link LoanLiquidationModel}.
     **/
    @Operation(summary = "fetch all loan liquidation requests", description = "fetch all loan liquidation requests")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanLiquidationModel>>> fetchAllLoanLiquidationRequests(@RequestParam(value = "page",  defaultValue = "0") int page,
                                                                                                              @RequestParam(value = "size", defaultValue = "50") int size){

        return ResponseEntity.ok(loanLiquidationService.fetchAllLoanLiquidationRequest(page, size));
    }

    /**
     * Defines an endpoint fetches the details of a single loan liquidation by request ID.
     * This endpoint retrieves the details of a specific loan liquidation request identified by its unique request ID.
     * The request ID should correspond to an existing liquidation request in the system.
     * The details returned include all relevant information about the liquidation, such as the customer, loan, and liquidation status.
     * @param requestId The unique identifier (UUID) of the loan liquidation request to retrieve.
     * @return A {@link ResponseEntity} containing a {@link ResponseBodyWrapperDto} that wraps a {@link LoanLiquidationModel}.
     **/
    @Operation(summary = "fetch single loan liquidation detail", description = "fetch loan liquidation by request id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })

    @GetMapping(value = "/{requestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanLiquidationModel>> fetchLoanLiquidation(@PathVariable UUID requestId){

        return ResponseEntity.ok(loanLiquidationService.fetchLiquidationByRequestId(requestId));
    }

    @Operation(summary = "fetch loan outstanding balances", description = "fetch loan outstanding balances")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401",description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @GetMapping(value = "/outstanding-balance/{loanId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanOutstandingBalanceDto>> fetchLoanOutstandingBalance(@PathVariable(value = "loanId") UUID loanId){

        return ResponseEntity.ok(loanLiquidationService.fetchLoanOutstandingBalance(loanId));
    }



    @Operation(
            summary = "Bulk liquidation upload from CSV file",
            description = "Uploads a CSV file containing multiple loan liquidation records for bulk validation. " +
                    "The file is validated and each row is stored in the bulk liquidation request table together with a batch summary.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk liquidation file uploaded and validated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid file format or validation errors",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PostMapping(value = "/bulk-upload", consumes = "multipart/form-data")
    public ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> bulkLiquidationUploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("loanType") LoanTypesEnum loanType) {
        try {
            List<LoanLiquidationRequestUploadModel> liquidationRequests =
                    bulkLoanLiquidationService.processBulkLiquidationUploadFile(file, loanType);

            List<LoanLiquidationRequestUploadModel> successfulRecords = liquidationRequests.stream()
                    .filter(record -> LoanStatus.PENDING.equals(record.getStatus()))
                    .toList();
            List<LoanLiquidationRequestUploadModel> failedRecords = liquidationRequests.stream()
                    .filter(record -> LoanStatus.FAILED.equals(record.getStatus()))
                    .toList();

            List<LoanUploadResponse.FailedLoanUpload> failedUploads = failedRecords.stream()
                    .map(record -> LoanUploadResponse.FailedLoanUpload.builder()
                            .accountNumber(record.getLoanAccount())
                            .customerId(record.getCustomerId())
                            .failureReason(record.getStatusDescription())
                            .build())
                    .toList();

            String batchId = !liquidationRequests.isEmpty() ? liquidationRequests.get(0).getBatchId() : null;
            String message = String.format("Processed %d bulk liquidation requests: %d successful, %d failed. Processing pending requests.",
                    liquidationRequests.size(), successfulRecords.size(), failedRecords.size());

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), LoanUploadResponse.builder()
                    .batchId(batchId)
                    .totalCount(liquidationRequests.size())
                    .successCount(successfulRecords.size())
                    .failedCount(failedRecords.size())
                    .message(message)
                    .failedRecords(failedUploads)
                    .build()));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new ExcelProcessingException("Error processing bulk liquidation file: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Review bulk loan liquidation",
            description = "Process review for all validated records in a bulk liquidation batch. " +
                    "Moves all VALIDATED liquidation rows in the batch to PENDING_APPROVAL status.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk liquidation review processed successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = BulkLoanApprovalResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid batch ID or no validated liquidation rows found",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PutMapping("/review")
    @DuplicatePrevention(cacheKey = "batchId", useTimeBasedPrevention = true)
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> bulkLiquidationReview(
            @Valid @RequestBody BulkLoanReviewRequest request) {
        try {
            BulkLoanApprovalResponse response = bulkLoanLiquidationService.processBulkLiquidationReview(
                    request.getBatchId(),
                    request.getComment()
            );
            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), response));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Error processing bulk liquidation review: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Approve bulk liquidation batch",
            description = "Approves or rejects a validated bulk liquidation batch and processes full and partial liquidation rows separately.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk liquidation approval processed successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = BulkLoanApprovalResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid batch ID or approval status",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PostMapping(value = "/bulk-approve", produces = MediaType.APPLICATION_JSON_VALUE)
    @DuplicatePrevention(cacheKey = "batchId")
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> bulkLiquidationApprove(
            @Valid @RequestBody BulkLoanApprovalRequest request) {
        try {
            BulkLoanApprovalResponse response = bulkLoanLiquidationService.processBulkLiquidationApproval(
                    request.getBatchId(),
                    request.getStatus(),
                    request.getComment()
            );
            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), response));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Error processing bulk liquidation approval: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Fetch bulk liquidation requests by batch ID",
            description = "Retrieves all non-deleted bulk liquidation request rows for a liquidation batch.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk liquidation requests retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Batch not found or invalid batch type",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping(value = "/bulk-upload/{batchId}/requests", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<BulkLiquidationBatchResponse>> fetchBulkLiquidationRequestsByBatchId(
            @PathVariable String batchId,
            @ModelAttribute BulkLiquidationSearchCriteria criteria) {
        return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(),
                bulkLoanLiquidationService.fetchBulkLiquidationRequestsByBatchId(batchId, criteria)));
    }


    @Operation(
            summary = "Soft delete one or more bulk liquidation requests",
            description = """
                    Soft deletes one or more individual request records within a bulk liquidation batch.

                    Each ID is processed independently — a failure on one does not prevent the others from being deleted.
                    The response always returns HTTP 200 and contains two arrays:
                    - `deleted`: IDs that were successfully soft-deleted.
                    - `failed`: objects with the ID and the reason it could not be deleted.

                    **Rules:**
                    - Only the user who created the batch can delete its requests.
                    - Requests belonging to a batch in `APPROVED` or `REJECTED` status cannot be deleted.
                    - A request that has already been soft-deleted will appear in `failed`.

                    **Side effect:** After each successful delete the batch summary `totalCount`, `successfulCount`,
                    and `failedCount` are recalculated from the remaining active requests.

                    **Sample request body:**
                    ```json
                    [
                      "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
                      "b2c3d4e5-f6a7-8901-bcde-f12345678901"
                    ]
                    ```

                    **Sample response:**
                    ```json
                    {
                      "deleted": ["a1b2c3d4-e5f6-7890-abcd-ef1234567890"],
                      "failed": [
                        {
                          "id": "b2c3d4e5-f6a7-8901-bcde-f12345678901",
                          "reason": "Request has already been deleted: b2c3d4e5-f6a7-8901-bcde-f12345678901"
                        }
                      ]
                    }
                    ```
                    """,
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Operation completed. Check `deleted` and `failed` arrays for per-item results.",
                    content = @Content(mediaType = "application/json")),
            @ApiResponse(responseCode = "400", description = "No request IDs provided",
                    content = @Content(mediaType = "application/json")),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(mediaType = "application/json"))
    })
    @DeleteMapping(value = "/bulk-upload/requests", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<BulkLiquidationDeleteResponse>> deleteBulkLiquidationRequest(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "List of bulk liquidation request IDs to soft-delete",
                    required = true
            )
            @RequestBody List<UUID> requestIds) {
        BulkLiquidationDeleteResponse result = bulkLoanLiquidationService.deleteBulkLiquidationRequests(requestIds);
        return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), result));
    }

    @Operation(
            summary = "Soft delete a bulk liquidation batch",
            description = "Soft deletes a bulk liquidation batch and all its associated request records. " +
                    "Only the initiator of the batch can delete it. Batches in APPROVED or REJECTED status cannot be deleted.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Batch deleted successfully",
                    content = @Content(mediaType = "application/json")),
            @ApiResponse(responseCode = "400", description = "Batch not found, invalid status, or unauthorized",
                    content = @Content(mediaType = "application/json")),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(mediaType = "application/json"))
    })
    @DeleteMapping(value = "/bulk-upload/{batchId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<String>> deleteBulkLiquidationBatch(
            @PathVariable String batchId) {
        bulkLoanLiquidationService.deleteBulkLiquidationBatch(batchId);
        return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(),
                "Bulk liquidation batch deleted successfully"));
    }

    private co.peerless.seabaas.dto.response.ResponseStatusDto createResponseStatusDto() {
        co.peerless.seabaas.dto.response.ResponseStatusDto status = new co.peerless.seabaas.dto.response.ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

}

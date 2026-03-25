package co.peerless.seabaas.controller;


import co.peerless.seabaas.dto.request.*;
import co.peerless.seabaas.dto.response.BatchStatusResponse;
import co.peerless.seabaas.dto.response.LoanInterestRateDtoV2;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.duplicate.prevention.DuplicatePrevention;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
import co.peerless.seabaas.services.InterestRateModificationService;
import co.peerless.seabaas.util.ExcelProcessingUtil;
import co.peerless.seabaas.util.annotations.ValidCsvFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Defines an API for Loan Modification
 */
@Tag(name = "Interest Rate Modification", description = "Interest Rate Modification APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/interest-rate-modification")
@Validated
@RequiredArgsConstructor
public class InterestRateModificationController {
    private final InterestRateModificationService loanUpdateService;


    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(UUID.class, new UUIDEditor());
    }


    @Operation(
            summary = "Bulk Interest Update from CSV file",
            description = "Upload CSV file with columns loanAccount and interestRate for interest rate update. " +
                    "The file is validated and processed asynchronously in the background. " +
                    "Returns immediately with validation results while processing continues.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "File uploaded and processing initiated successfully",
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
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error processing CSV file",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @PostMapping(value = "/batch/upload", consumes = "multipart/form-data", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> processCsv(@Valid @ValidCsvFile @RequestParam(name = "file") MultipartFile file,
                                                                                 @Parameter(required = true) @NotNull(message = "loanType is mandatory") @RequestParam(name = "loanType") LoanTypesEnum loanType
    ) throws IOException {
        String batchId = UUID.randomUUID().toString();
        List<LoanInterestRateDtoV2> parsedRows =
                ExcelProcessingUtil.convertCSVRows(file);

        BulkLoanSummaryModel summaryModel = loanUpdateService
                .persistBulkLoanSummary(parsedRows, loanType.name(), batchId, file.getOriginalFilename());
        loanUpdateService.processBulkLoanInterestRates(parsedRows, summaryModel);
        return ResponseEntity.ok(loanUpdateService.getInitialValidationResponse(parsedRows, batchId));
    }


    @Operation(
            summary = "Get Bulk Summary",
            description = "Return the summary status of a bulk interest change request. ",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "batch does not exist",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not get batch status. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @GetMapping("/batch/{batchId}/status")
    public ResponseEntity<ResponseBodyWrapperDto<BatchStatusResponse>> getBatchStatus(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.getBatchStatus(batchId));
    }


    @Operation(
            summary = "Get bulk records",
            description = "Return records in a bulk interest update request. ",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "batchId is mandatory",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not get record. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @GetMapping("/batch/{batchId}/records")
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanInterestUploadModel>>> fetchBatchRecord(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId,
            @Parameter(description = "Include deleted items in the response", example = "false") @RequestParam(defaultValue = "false") boolean isDeleted,
            @ModelAttribute BulkLoanSearchCriteria searchCriteria,
            @PageableDefault(page = 0, size = 20) Pageable pageable) {

        searchCriteria.setBatchId(batchId);

        return ResponseEntity.ok(loanUpdateService.getBatchRecords(searchCriteria, isDeleted, pageable));
    }


    @Operation(
            summary = "Update a record in Bulk request",
            description = "Updates a record in a bulk upload. ",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "id is mandatory",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not update record. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY')")
    @PutMapping("/batch/record/{id}")
    public ResponseEntity<ResponseBodyWrapperDto<String>> updateRecordById(
            @Parameter(required = true) @NotBlank(message = "id is mandatory") @PathVariable UUID id,
            @RequestBody @Valid LoanInterestRequestUpdateDto requestUpdateDto) {
        return ResponseEntity.ok(loanUpdateService.updateRecordById(id, requestUpdateDto));
    }


    @Operation(
            summary = "delete one or more records from a batch",
            description = "Soft deletes one or more bulk loan requests by setting isDeleted to true.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "id is mandatory",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not delete record. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @DeleteMapping("/batch/record")
    public ResponseEntity<ResponseBodyWrapperDto<String>> deleteInterestChangeInterestRequest(
           @RequestBody DeleteBulkLoanRequest request) {
        return ResponseEntity.ok(loanUpdateService.deleteLoanInterestUpdateRequest(request));
    }

    @Operation(
            summary = "Submit for approval",
            description = "Submits bulk interest update for approval",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "batchId is mandatory",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not get submit batch. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY')")
    @PutMapping("/batch/{batchId}/review")
    @DuplicatePrevention(cacheKey = "batchId")
    public ResponseEntity<ResponseBodyWrapperDto<String>> submit(
            @RequestBody @Valid BulkInterestUpdateReviewRequest request) {
        return ResponseEntity.ok(loanUpdateService.submitForApproval(request));
    }

    /**
     * Maker withdraws batch.
     *
     * This endpoint withdraws batch from requesting approval.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link String} as the response body.
     **/
//    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY')")
//    @PostMapping("/batch/{batchId}/withdraw")
//    public ResponseEntity<ResponseBodyWrapperDto<String>> withdraw(
//            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
//        return ResponseEntity.ok(loanUpdateService.withdrawBatch(batchId));
//    }


    @Operation(
            summary = "Delete batch",
            description = "Deletes the bulk upload. ",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "batchId is mandatory",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not delete batch. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @DeleteMapping("/batch/{batchId}")
    public ResponseEntity<ResponseBodyWrapperDto<String>> deleteBulkInterestChangeRequest(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.deleteBulkLoanInterestUpdateRequest(batchId));
    }


    /**
     * Defines an endpoint to Fetch pending batches.
     *
     * This endpoint Fetches pending batches.
     * .
     *
     * @return A {@link ResponseEntity} containing a {@link List<BatchStatusResponse>} as the response body.
     **/

    @Operation(
            summary = "Get Pending Bulk Uploads",
            description = "Returns bulk uploads pending approval.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "No pending batch",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not get pending batch. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @GetMapping("/batch/pending")
    public ResponseEntity<ResponseBodyWrapperDto<List<BatchStatusResponse>>> getPendingBatch() {
        return ResponseEntity.ok(loanUpdateService.getPendingBatch());
    }


    @Operation(
            summary = "Approve or Reject a batch",
            description = "Approves or reject a bulk interest change upload request. ",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "batchId is mandatory",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Could not get batch status. Please try again.",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @PostMapping("/batch/{batchId}/approve")
    @DuplicatePrevention(cacheKey = "batchId")
    public ResponseEntity<ResponseBodyWrapperDto<String>> approve(
            @RequestBody @Valid BulkInterestUpdateApprovalRequest request) {
        return ResponseEntity.ok(loanUpdateService.approveBatch(request));
    }


    /**
     * Defines an endpoint to reject pending batch.
     *
     * This endpoint reject batch.
     * .
     *  @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link String} as the response body.
     **/
//    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
//    @PostMapping("/batch/{batchId}/reject")
//    public ResponseEntity<ResponseBodyWrapperDto<String>> reject(
//            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
//        return ResponseEntity.ok(loanUpdateService.rejectBatch(batchId));
//    }



//    @Operation(
//            summary = "Bulk Interest Update Report",
//            description = "Returns the bulk records given the batchId, status and searchCriteria passed.",
//            security = @SecurityRequirement(name = "bearer-key")
//    )
//    @ApiResponses(value = {
//            @ApiResponse(
//                    responseCode = "200",
//                    description = "File uploaded and processing initiated successfully",
//                    content = @Content(
//                            mediaType = "application/json",
//                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
//                    )
//            ),
//            @ApiResponse(
//                    responseCode = "400",
//                    description = "batch does not exist!",
//                    content = @Content(mediaType = "application/json")
//            ),
//            @ApiResponse(
//                    responseCode = "401",
//                    description = "Unauthorized - Invalid or missing access token",
//                    content = @Content(mediaType = "application/json")
//            ),
//            @ApiResponse(
//                    responseCode = "500",
//                    description = "Could not get batch record. Please try again.",
//                    content = @Content(mediaType = "application/json")
//            )
//    })
//    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
//    @GetMapping("/failure-report/{batchId}")
//    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanInterestUploadModel>>> getFailureReport(
//            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId,
//            @NotNull(message = "page is mandatory")@RequestParam("page") @Parameter(name = "page", description = "page number", example = "1", required = true) final int page,
//            @NotNull(message = "size is mandatory") @RequestParam("size") @Parameter(name = "size", description = "number of records to be displayed on a page", example = "10", required = true) final int size,
//            @NotBlank(message = "sortBy is mandatory") @RequestParam("sortBy") @Parameter(name = "sortBy", description = "sort page by which field", example = "lm_status", required = true) final String sortBy,
//            @NotBlank(message = "sortOrder is mandatory") @RequestParam("sortOrder") @Parameter(name = "sortOrder", description = "order of sort", example = "ASC", required = true) final String sortOrder) {
//
//        return ResponseEntity.ok(loanUpdateService.getFailureReport(batchId, page, size, sortBy, sortOrder));
//    }

}

package co.peerless.seabaas.controller;


import co.peerless.seabaas.dto.request.LoanInterestRequestUpdateDto;
import co.peerless.seabaas.dto.response.BatchStatusResponse;
import co.peerless.seabaas.dto.response.LoanInterestRateDtoV2;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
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
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.propertyeditors.UUIDEditor;
import org.springframework.data.domain.Page;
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


    /**
     * Defines an endpoint to upload CSV file containing loanAccount and interestRate.
     *
     * This endpoint allows the client to Upload a CSV file for validation of the interest rates and loan account before processing.
     * .
     *
     * @param file This is of type Multipart.
     *
     * @return A {@link ResponseEntity} containing a {@link Map <String,Object>} as the response body.
     **/
    @Operation(summary = "Upload CSV file", description = "Upload CSV file with columns loanAccount and interestRate and process the loan repayment schedule going forward")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @PostMapping(value = "/batch/upload", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> processCsv(@Valid @ValidCsvFile @RequestParam(name = "file") MultipartFile file,
                                                          @Parameter(required = true) @NotBlank(message = "loanType is mandatory") @RequestParam(name = "loanType") String loanType,
                                                          @Parameter(required = true) @NotBlank(message = "fileId is mandatory") @RequestParam(name = "fileId") String fileId) throws IOException {
        String batchId = UUID.randomUUID().toString();
        List<LoanInterestRateDtoV2> parsedRows =
                ExcelProcessingUtil.convertCSVRows(file);
        BulkLoanSummaryModel summaryModel = loanUpdateService.persistBulkLoanSummary(parsedRows, loanType, batchId, file.getOriginalFilename(), fileId);
        loanUpdateService.processBulkLoanInterestRates(parsedRows, summaryModel);
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Validation Processing");
        response.put("data", batchId);

        return ResponseEntity.ok(response);
    }

    /**
     * Defines an endpoint to return the summary status of a bulk interest change request.
     *
     * This endpoint allows the user to input the batchId as a path parameter.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link BatchStatusResponse} as the response body.
     **/
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @GetMapping("/batch/{batchId}/status")
    public ResponseEntity<ResponseBodyWrapperDto<BatchStatusResponse>> getBatchStatus(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.getBatchStatus(batchId));
    }


    /**
     * Defines an endpoint to return the individual records and status of a bulk interest change request.
     *
     * This endpoint allows the user to input the batchId as a path parameter.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link LoanInterestUploadModel} as the response body.
     **/
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @GetMapping("/batch/{batchId}/records")
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanInterestUploadModel>>> fetchBatchRecord(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId,
            @NotNull(message = "page is mandatory") @RequestParam("page") @Parameter(name = "page", description = "page number", example = "1", required = true) final int page,
            @NotNull(message = "size is mandatory") @RequestParam("size") @Parameter(name = "size", description = "number of records to be displayed on a page", example = "10", required = true) final int size,
            @NotBlank(message = "sortBy is mandatory") @RequestParam("sortBy") @Parameter(name = "sortBy", description = "sort page by which field", example = "lm_status", required = true) final String sortBy,
            @NotBlank(message = "sortOrder is mandatory") @RequestParam("sortOrder") @Parameter(name = "sortOrder", description = "order of sort", example = "ASC", required = true) final String sortOrder) {

        return ResponseEntity.ok(loanUpdateService.getBatchRecords(batchId, page, size, sortBy, sortOrder));
    }

    /**
     * Modify a row (fix invalid data)
     *
     * This endpoint Modifies a row (fix invalid data).
     * .
     *
     * @param id is of type UUID .
     * @param requestUpdateDto is of type LoanInterestRequestUpdateDto
     *
     * @return A {@link ResponseEntity} containing a {@link String} as the response body.
     **/
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY')")
    @PutMapping("/batch/record/{id}")
    public ResponseEntity<ResponseBodyWrapperDto<String>> updateRecordById(
            @Parameter(required = true) @NotBlank(message = "id is mandatory") @PathVariable UUID id,
            @RequestBody @Valid LoanInterestRequestUpdateDto requestUpdateDto) {
        return ResponseEntity.ok(loanUpdateService.updateRecordById(id, requestUpdateDto));
    }

    /**
     * Defines an endpoint to delete an interest change request.
     *
     * This endpoint allows the user to delete a request from the bulk upload using the requestId as a path parameter.
     * .
     *
     * @param id is of type UUID .
     *
     * @return A {@link ResponseEntity} containing a {@link String} as the response body.
     **/
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @DeleteMapping("/batch/record/{id}")
    public ResponseEntity<ResponseBodyWrapperDto<String>> deleteInterestChangeInterestRequest(
            @Parameter(required = true) @NotBlank(message = "id is mandatory") @PathVariable UUID id) {
        return ResponseEntity.ok(loanUpdateService.deleteLoanInterestUpdateRequest(id));
    }

    /**
     * Submits batch interest change for approval.
     *
     * This endpoint submits batch interest change for approval.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link String} as the response body.
     **/
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY')")
    @PostMapping("/batch/{batchId}/submit")
    public ResponseEntity<ResponseBodyWrapperDto<String>> submit(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.submitForApproval(batchId));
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
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY')")
    @PostMapping("/batch/{batchId}/withdraw")
    public ResponseEntity<ResponseBodyWrapperDto<String>> withdraw(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.withdrawBatch(batchId));
    }

    /**
     * Defines an endpoint to delete bulk interest change request.
     *
     * This endpoint allows the user to delete the bulk upload request using the batchId as a path parameter.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link String} as the response body.
     **/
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
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @GetMapping("/batch/pending")
    public ResponseEntity<ResponseBodyWrapperDto<List<BatchStatusResponse>>> getPendingBatch() {
        return ResponseEntity.ok(loanUpdateService.getPendingBatch());
    }

    /**
     * Defines an endpoint to approve pending batch.
     *
     * This endpoint approve pending batch.
     * .
     *  @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link String} as the response body.
     **/
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @PostMapping("/batch/{batchId}/approve")
    public ResponseEntity<ResponseBodyWrapperDto<String>> approve(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.approveBatch(batchId));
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
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @PostMapping("/batch/{batchId}/reject")
    public ResponseEntity<ResponseBodyWrapperDto<String>> reject(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.rejectBatch(batchId));
    }


    /**
     * Defines an endpoint to return Failure-Report.
     *
     * This endpoint returns Failure Report.
     * .
     *
     * @param batchId is of type String .
     *
     * @return A {@link ResponseEntity} containing a {@link LoanInterestUploadModel} as the response body.
     **/
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @GetMapping("/failure-report/{batchId}")
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanInterestUploadModel>>> getFailureReport(
            @Parameter(required = true) @NotBlank(message = "batchId is mandatory") @PathVariable String batchId,
            @NotNull(message = "page is mandatory")@RequestParam("page") @Parameter(name = "page", description = "page number", example = "1", required = true) final int page,
            @NotNull(message = "size is mandatory") @RequestParam("size") @Parameter(name = "size", description = "number of records to be displayed on a page", example = "10", required = true) final int size,
            @NotBlank(message = "sortBy is mandatory") @RequestParam("sortBy") @Parameter(name = "sortBy", description = "sort page by which field", example = "lm_status", required = true) final String sortBy,
            @NotBlank(message = "sortOrder is mandatory") @RequestParam("sortOrder") @Parameter(name = "sortOrder", description = "order of sort", example = "ASC", required = true) final String sortOrder) {

        return ResponseEntity.ok(loanUpdateService.getFailureReport(batchId, page, size, sortBy, sortOrder));
    }

}

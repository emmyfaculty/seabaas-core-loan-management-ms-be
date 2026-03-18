package co.peerless.seabaas.controller;


import co.peerless.seabaas.dto.request.BulkRequestReviewDto;
import co.peerless.seabaas.dto.response.BatchStatusResponse;
import co.peerless.seabaas.dto.response.BulkRequestReviewResponse;
import co.peerless.seabaas.dto.response.LoanInterestRateDtoV2;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.model.lms.LoanInterestUploadModel;
import co.peerless.seabaas.services.LoanUpdateService;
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
@Tag(name = "Loan-Modification", description = "Loan Modification APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loanModification")
@Validated
@RequiredArgsConstructor
public class LoanModificationController {
    private final LoanUpdateService loanUpdateService;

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
    @PostMapping(value = "/interest-rate/bulk/upload", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> processCsv(@Valid @ValidCsvFile @RequestParam(name = "file") MultipartFile file) throws IOException {
        String batchId = UUID.randomUUID().toString();
        List<LoanInterestRateDtoV2> parsedRows =
                ExcelProcessingUtil.convertCSVRows(file);
        loanUpdateService.processBulkLoanInterestRates(parsedRows, batchId);
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", "0");
        response.put("statusDesc", "Success, Batch processing started");
        response.put("data", batchId);

        return ResponseEntity.ok(response);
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
    @GetMapping("/interest-rate/bulk/{batchId}")
    public ResponseEntity<ResponseBodyWrapperDto<Page<LoanInterestUploadModel>>> fetchBatchRecord(
            @PathVariable String batchId,
            @RequestParam("page") @Parameter(name = "page", description = "page number", example = "1") final int page,
            @RequestParam("size") @Parameter(name = "size", description = "number of records to be displayed on a page", example = "10") final int size,
            @RequestParam("sortBy") @Parameter(name = "sortBy", description = "sort page by which field", example = "lm_status") final String sortBy,
            @RequestParam("sortOrder") @Parameter(name = "sortOrder", description = "order of sort", example = "ASC") final String sortOrder) {

        return ResponseEntity.ok(loanUpdateService.getBatchRecords(batchId, page, size, sortBy, sortOrder));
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
    @GetMapping("/interest-rate/bulk/summary/{batchId}")
    public ResponseEntity<ResponseBodyWrapperDto<BatchStatusResponse>> getBatchStatus(
            @PathVariable String batchId) {
        return ResponseEntity.ok(loanUpdateService.getBatchStatus(batchId));
    }

    /**
     * Defines an endpoint to review bulk interest rate change using bulkRequestReviewDto .
     *
     * This endpoint allows a checker to approve an interest rate change request
     * .
     *
     * @param bulkRequestReviewDto is of type BulkRequestReviewDto .
     *
     * @return A {@link ResponseEntity} containing a {@link BulkRequestReviewResponse} as the response body.
     **/
    @Operation(summary = "Bulk loan interest rate update", description = "Receives the request of the loan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successful operation", content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = Map.class)) }),
            @ApiResponse(responseCode = "401", description = "Unauthorized", content = { @Content(schema = @Schema()) })
    })
    @PreAuthorize("hasAuthority('SUPER_ADMIN') or hasAuthority('INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY') or hasAuthority('INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY')")
    @PostMapping(value = "/interest-rate/bulk/review", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseBodyWrapperDto<List<BulkRequestReviewResponse>>> processBulkLoanInterestRateReview(@RequestBody BulkRequestReviewDto bulkRequestReviewDto) {

        return ResponseEntity.ok(loanUpdateService.reviewBulkInterestRate(bulkRequestReviewDto));
    }
}

package co.peerless.seabaas.controller;

import co.peerless.seabaas.dto.request.BulkLoanApprovalRequest;
import co.peerless.seabaas.dto.request.BulkLoanReviewRequest;
import co.peerless.seabaas.dto.request.BulkLoanSearchCriteria;
import co.peerless.seabaas.dto.request.DeleteBulkLoanRequest;
import co.peerless.seabaas.dto.request.DeleteBulkLoanSummaryRequest;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.BulkLoanBatchResponse;
import co.peerless.seabaas.dto.response.BulkLoanPageResponse;
import co.peerless.seabaas.dto.response.BulkUploadStatsResponse;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.duplicate.prevention.DuplicatePrevention;
import co.peerless.seabaas.enums.LoanBookingType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.services.BulkLoanProcessorAsync;
import co.peerless.seabaas.services.BulkLoanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;
import java.util.UUID;


@Tag(name = "Bulk-Loan-loan", description = "Bulk Loan loan APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/bulk-loans")
@Validated
@Slf4j
public class BulkLoanController {

    private final BulkLoanService bulkLoanService;
    private final BulkLoanProcessorAsync bulkLoanProcessorAsync;

    public BulkLoanController(BulkLoanService bulkLoanService,
                              BulkLoanProcessorAsync bulkLoanProcessorAsync) {
        this.bulkLoanService = bulkLoanService;
        this.bulkLoanProcessorAsync = bulkLoanProcessorAsync;
    }

    @Operation(
            summary = "Bulk loans from Excel file",
            description = "Uploads an Excel file containing multiple loan records for bulk processing. " +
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
                    description = "Error processing Excel file",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> bulkUploadFile(
            @Parameter(
                    description = "Excel file (.xlsx, .xls) or CSV file containing loan records to upload",
                    required = true,
                    content = @Content(mediaType = "application/octet-stream")
            )
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "Type of loan being uploaded (optional)")
            @RequestParam(value = "loanType", required = false) LoanTypesEnum loanType) {
        try {
            List<BulkLoanRequestModel> bulkLoanRequests = bulkLoanService.processBulkUploadFileToBulkRequest(file, loanType);

            List<BulkLoanRequestModel> successfulRecords = new ArrayList<>();
            List<BulkLoanRequestModel> failedRecords = new ArrayList<>();

            for (BulkLoanRequestModel loan : bulkLoanRequests) {
                if ("FAILED".equals(loan.getStatus().name())) {
                    failedRecords.add(loan);
                } else {
                    successfulRecords.add(loan);
                }
            }

            List<LoanUploadResponse.FailedLoanUpload> failedLoanUploads = new ArrayList<>();
            for (BulkLoanRequestModel failed : failedRecords) {
                failedLoanUploads.add(LoanUploadResponse.FailedLoanUpload.builder()
                        .accountNumber(failed.getAcctNo())
                        .customerId(failed.getCustomerId() != null ? failed.getCustomerId() : null)
                        .failureReason(failed.getFailureReason())
                        .build());
            }

            String message = String.format("Processed %d bulk loan requests: %d successful, %d failed. Processing pending requests asynchronously in the background.",
                    bulkLoanRequests.size(), successfulRecords.size(), failedRecords.size());

            // Get batchId from the first record (all records in a batch share the same batchId)
            String batchId = !bulkLoanRequests.isEmpty() ? bulkLoanRequests.get(0).getBatchId() : null;

            // Trigger async processing - this will not block the response
            // The processing happens in the background while the response is returned immediately
            try {
                bulkLoanProcessorAsync.processBulkLoanRequestsAsync(bulkLoanRequests);
                log.info("Async processing initiated for {} bulk loan requests", bulkLoanRequests.size());
            } catch (Exception e) {
                // Log error but don't fail the request - async processing can be retried later
                log.error("Failed to initiate async processing, but request will continue: {}", e.getMessage(), e);
            }

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), LoanUploadResponse.builder()
                    .batchId(batchId)
                    .totalCount(bulkLoanRequests.size())
                    .successCount(successfulRecords.size())
                    .failedCount(failedRecords.size())
                    .message(message)
                    .failedRecords(failedLoanUploads)
                    .build()));
        } catch (BadRequestException e) {
            // Let BadRequestException propagate to return 400 status
            throw e;
        } catch (Exception e) {
            throw new ExcelProcessingException("Error processing Excel file: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Approve or reject bulk loan loans",
            description = "Process approval or rejection for all loans in a bulk loan batch. " +
                    "Takes a batch ID and status (APPROVE or REJECT) to process all pending loans in the batch.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk approval processed successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid batch ID or status",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Batch not found",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PostMapping("/approve")
    @DuplicatePrevention(cacheKey = "batchId")
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> bulkLoanApprove(
            @Valid @RequestBody BulkLoanApprovalRequest request) {
        try {
            log.info("Processing bulk loan approval for batchId: {}, status: {}, comment: {}", 
                    request.getBatchId(), request.getStatus(), request.getComment());

            BulkLoanApprovalResponse response = bulkLoanService.processBulkLoanApproval(
                    request.getBatchId(),
                    request.getStatus(),
                    request.getComment()
            );

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), response));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error processing bulk loan approval: {}", e.getMessage(), e);
            throw new BadRequestException("Error processing bulk approval: " + e.getMessage());
        }
    }



    @Operation(
            summary = "Review bulk loans",
            description = "Process review for all loans in a bulk loan batch. " +
                    "Takes a batch ID and updates all VALIDATED loans to PENDING_APPROVAL status. " +
                    "This is typically done by a reviewer before the final approval step.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk review processed successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = BulkLoanApprovalResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid batch ID or no validated loans found",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Batch not found",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PutMapping("/review")
    @DuplicatePrevention(cacheKey = "batchId")
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> bulkLoanReview(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Review request containing batch ID and optional comment",
                    required = true,
                    content = @Content(schema = @Schema(implementation = BulkLoanReviewRequest.class))
            )
            @Valid @RequestBody BulkLoanReviewRequest request) {
        try {
            log.info("Processing bulk loan review for batchId: {}, comment: {}",
                    request.getBatchId(), request.getComment());

            BulkLoanApprovalResponse response = bulkLoanService.processBulkLoanReview(
                    request.getBatchId(),
                    request.getComment()
            );

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), response));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error processing bulk loan review: {}", e.getMessage(), e);
            throw new BadRequestException("Error processing bulk review: " + e.getMessage());
        }
    }



    @Operation(
            summary = "List bulk loan summaries with pagination",
            description = "Retrieves a paginated list of bulk loan summaries ordered by creation date.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk loan summaries retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> listBulkLoanRequests(
            @Parameter(description = "Page number (0-based)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size", example = "20")
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Filter by status (can provide multiple values)",
                    example = "PENDING, PENDING_APPROVAL, VALIDATING, VALIDATED, FAILED, APPROVED, REJECTED ")
            @RequestParam(required = false) List<String> statuses,
            @Parameter(description = "Batch ID to filter by", example = "batch-123-456")
            @RequestParam(required = false) String batchId,
            @Parameter(description = "Summary record ID to filter by")
            @RequestParam(required = false) UUID id,
            @Parameter(description = "Single status to filter by", example = "PENDING_APPROVAL")
            @RequestParam(required = false) LoanStatus status,
            @Parameter(description = "Total count to filter by", example = "100")
            @RequestParam(required = false) Integer totalCount,
            @Parameter(description = "Successful count to filter by", example = "90")
            @RequestParam(required = false) Integer successfulCount,
            @Parameter(description = "Failed count to filter by", example = "10")
            @RequestParam(required = false) Integer failedCount,
            @Parameter(description = "Total amount to filter by", example = "500000.00")
            @RequestParam(required = false) java.math.BigDecimal totalAmount,
            @Parameter(description = "Loan type to filter by", example = "INDIVIDUAL")
            @RequestParam(required = false) String loanType,
            @Parameter(description = "Loan booking type to filter by", example = "NEW")
            @RequestParam(required = false) LoanBookingType loanBookingType,
            @Parameter(description = "File name to filter by", example = "bulk_loans.csv")
            @RequestParam(required = false) String fileName,
            @Parameter(description = "File ID to filter by", example = "file-123")
            @RequestParam(required = false) String fileId,
            @Parameter(description = "File URL to filter by")
            @RequestParam(required = false) String fileUrl,
            @Parameter(description = "Upload file name to filter by", example = "upload.csv")
            @RequestParam(required = false) String uploadFileName,
            @Parameter(description = "Created by to filter by", example = "user123")
            @RequestParam(required = false) String createdBy,
            @Parameter(description = "Created date from (inclusive)", example = "2024-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdAtFrom,
            @Parameter(description = "Created date to (inclusive)", example = "2024-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdAtTo,
            @Parameter(description = "Updated date from (inclusive)", example = "2024-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate updatedAtFrom,
            @Parameter(description = "Updated date to (inclusive)", example = "2024-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate updatedAtTo,
            @Parameter(description = "Last modified by ID to filter by")
            @RequestParam(required = false) UUID lastModifiedById,
            @Parameter(description = "Last modified by to filter by", example = "user123")
            @RequestParam(required = false) String lastModifiedBy,
            @Parameter(description = "Last modified date from (inclusive)", example = "2024-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastModifiedDateFrom,
            @Parameter(description = "Last modified date to (inclusive)", example = "2024-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastModifiedDateTo,
            @Parameter(description = "Reviewed by to filter by", example = "reviewer1")
            @RequestParam(required = false) String reviewedBy,
            @Parameter(description = "Reviewer branch to filter by", example = "MAIN")
            @RequestParam(required = false) String reviewerBranch,
            @Parameter(description = "Reviewed by ID to filter by")
            @RequestParam(required = false) UUID reviewedById,
            @Parameter(description = "Reviewed date from (inclusive)", example = "2024-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reviewedDateFrom,
            @Parameter(description = "Reviewed date to (inclusive)", example = "2024-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reviewedDateTo) {
        try {
            Pageable pageable = PageRequest.of(page, size);

            BulkLoanSearchCriteria criteria = BulkLoanSearchCriteria.builder()
                    .statuses(statuses)
                    .batchId(batchId)
                    .id(id)
                    .status(status)
                    .totalCount(totalCount)
                    .successfulCount(successfulCount)
                    .failedCount(failedCount)
                    .totalAmount(totalAmount)
                    .loanType(loanType)
                    .loanBookingType(loanBookingType)
                    .fileName(fileName)
                    .fileId(fileId)
                    .fileUrl(fileUrl)
                    .uploadFileName(uploadFileName)
                    .createdBy(createdBy)
                    .createdAtFrom(createdAtFrom)
                    .createdAtTo(createdAtTo)
                    .updatedAtFrom(updatedAtFrom)
                    .updatedAtTo(updatedAtTo)
                    .lastModifiedById(lastModifiedById)
                    .lastModifiedBy(lastModifiedBy)
                    .lastModifiedDateFrom(lastModifiedDateFrom)
                    .lastModifiedDateTo(lastModifiedDateTo)
                    .reviewedBy(reviewedBy)
                    .reviewerBranch(reviewerBranch)
                    .reviewedById(reviewedById)
                    .reviewedDateFrom(reviewedDateFrom)
                    .reviewedDateTo(reviewedDateTo)
                    .build();

            BulkLoanPageResponse results = bulkLoanService.searchBulkLoanRequests(criteria, pageable);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), results));
        } catch (Exception e) {
            log.error("Error listing bulk loan summaries: {}", e.getMessage(), e);
            throw new BadRequestException("Error retrieving bulk loan summaries: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Get bulk loan request by ID",
            description = "Retrieves a single bulk loan request by its unique identifier.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk loan request retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Bulk loan request not found",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping("/{requestId}")
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanRequestModel>> getBulkLoanRequestById(
            @Parameter(description = "Bulk loan request ID", required = true)
            @PathVariable UUID requestId) {
        try {
            log.info("Retrieving bulk loan request with ID: {}", requestId);

            BulkLoanRequestModel bulkLoanRequest = bulkLoanService.getBulkLoanRequestById(requestId);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), bulkLoanRequest));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error retrieving bulk loan request: {}", e.getMessage(), e);
            throw new BadRequestException("Error retrieving bulk loan request: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Delete bulk loan requests",
            description = "Soft deletes one or more bulk loan requests by setting isDeleted to true.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk loan requests deleted successfully",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "One or more bulk loan requests not found",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @DeleteMapping
    public ResponseEntity<ResponseBodyWrapperDto<String>> deleteBulkLoanRequests(
            @RequestBody DeleteBulkLoanRequest request) {
        try {
            log.info("Deleting {} bulk loan request(s)", request.getRequestIds().size());

            int deletedCount = bulkLoanService.deleteBulkLoanRequests(request.getRequestIds());

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), 
                    String.format("%d loan request(s) deleted successfully", deletedCount)));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error deleting bulk loan requests: {}", e.getMessage(), e);
            throw new BadRequestException("Error deleting bulk loan requests: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Delete bulk loan summaries",
            description = "Soft deletes one or more bulk loan summaries and all associated loan requests by setting isDeleted to true. " +
                    "Only summaries that are NOT in APPROVED or REJECTED status can be deleted.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk loan summaries deleted successfully",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "One or more summaries not found or in invalid status (APPROVED/REJECTED)",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @DeleteMapping("/bulk-loan")
    public ResponseEntity<ResponseBodyWrapperDto<String>> deleteBulkLoanSummaries(
            @RequestBody DeleteBulkLoanSummaryRequest request) {
        try {
            log.info("Deleting {} bulk loan summar(ies)", request.getBatchIds().size());

            int deletedCount = bulkLoanService.deleteBulkLoanSummaries(request.getBatchIds());

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(),
                    String.format("%d bulk loan summar(ies) and associated requests deleted successfully", deletedCount)));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error deleting bulk loan summaries: {}", e.getMessage(), e);
            throw new BadRequestException("Error deleting bulk loan summaries: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Get batch details by batch ID",
            description = "Retrieves the batch summary and all bulk loan requests in the batch. " +
                    "Returns comprehensive information including loan status, file details, and all loan items. " +
                    "By default, only non-deleted items are returned. Set includeDeleted=true to include deleted items.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Batch details retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Batch not found",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping("/batch/{batchId}")
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> getBatchByBatchId(
            @Parameter(description = "Batch ID to retrieve", required = true, example = "batch-123-456")
            @PathVariable String batchId,
            @Parameter(description = "Include deleted items in the response", example = "false")
            @RequestParam(defaultValue = "false") boolean includeDeleted,
            @Parameter(description = "List of statuses to filter by", example = "PENDING_APPROVAL,APPROVED")
            @RequestParam(required = false) List<String> statuses,
            @Parameter(description = "Customer ID to filter by", example = "cust-456")
            @RequestParam(required = false) String customerId,
            @Parameter(description = "Account number to filter by", example = "1234567890")
            @RequestParam(required = false) String accountNumber,
            @Parameter(description = "Product name to filter by", example = "Personal Loan")
            @RequestParam(required = false) String productName,
            @Parameter(description = "Validation status to filter by", example = "VALIDATED")
            @RequestParam(required = false) String validationStatus,
            @Parameter(description = "Single status to filter by", example = "PENDING_APPROVAL")
            @RequestParam(required = false) LoanStatus status,
            @Parameter(description = "Loan type name to filter by", example = "INDIVIDUAL")
            @RequestParam(required = false) String loanTypeName,
            @Parameter(description = "Created date from (inclusive)", example = "2024-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) java.time.LocalDate dateFrom,
            @Parameter(description = "Created date to (inclusive)", example = "2024-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) java.time.LocalDate dateTo,
            @Parameter(description = "Search term (customer name, account number, customer ID, batch ID)", example = "John")
            @RequestParam(required = false) String searchTerm) {
        try {
            log.info("Retrieving batch details for batchId: {}, includeDeleted: {}, statuses: {}, customerId: {}, accountNumber: {}, productName: {}, validationStatus: {}, status: {}, loanTypeName: {}, dateFrom: {}, dateTo: {}, searchTerm: {}",
                    batchId, includeDeleted, statuses, customerId, accountNumber, productName, validationStatus, status, loanTypeName, dateFrom, dateTo, searchTerm);

            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(batchId)
                    .statuses(statuses)
                    .customerId(customerId)
                    .accountNumber(accountNumber)
                    .productName(productName)
                    .validationStatus(validationStatus)
                    .status(status)
                    .loanTypeName(loanTypeName)
                    .dateFrom(dateFrom)
                    .dateTo(dateTo)
                    .searchTerm(searchTerm)
                    .build();

            BulkLoanBatchResponse batchResponse = bulkLoanService.getBatchByBatchId(searchCriteria, includeDeleted);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), batchResponse));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error retrieving batch details: {}", e.getMessage(), e);
            throw new BadRequestException("Error retrieving batch details: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Get bulk loan statistics",
            description = "Retrieves statistics for all bulk loan batches including counts by status and total amounts. " +
                    "Provides an overview of all bulk loan (approved, pending, rejected, failed, etc.). " +
                    "Can be filtered by loan type (INDIVIDUAL or CORPORATE).",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Statistics retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(mediaType = "application/json")
            )
    })
    @GetMapping("/stats")
    public ResponseEntity<ResponseBodyWrapperDto<BulkUploadStatsResponse>> getBulkUploadStats(
            @Parameter(description = "Loan type to filter by (INDIVIDUAL or CORPORATE)", example = "INDIVIDUAL")
            @RequestParam(required = false) LoanTypesEnum loanType,
            @Parameter(description = "Filter deleted batches (default false)", example = "false")
            @RequestParam(required = false, defaultValue = "false") boolean isDeleted) {
        try {
            log.info("Retrieving bulk loan statistics for loanType: {}, isDeleted: {}", loanType, isDeleted);

            BulkUploadStatsResponse stats = bulkLoanService.getBulkUploadStats(loanType, isDeleted);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), stats));
        } catch (Exception e) {
            log.error("Error retrieving bulk loan statistics: {}", e.getMessage(), e);
            throw new BadRequestException("Error retrieving bulk loan statistics: " + e.getMessage());
        }
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}

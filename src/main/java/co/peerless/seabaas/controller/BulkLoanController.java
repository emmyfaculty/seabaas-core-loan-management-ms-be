package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.dto.request.BulkLoanApprovalRequest;
import co.peerless.seabaas.dto.request.BulkLoanSearchCriteria;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.BulkLoanBatchResponse;
import co.peerless.seabaas.dto.response.BulkLoanPageResponse;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.services.BulkLoanProcessorAsync;
import co.peerless.seabaas.services.BulkLoanUploadService;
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
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;


@Tag(name = "Bulk-Loan-Upload", description = "Bulk Loan Upload APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/bulk-loans")
@Validated
@Slf4j
public class BulkLoanController {

    private final BulkLoanUploadService bulkLoanUploadService;
    private final BulkLoanProcessorAsync bulkLoanProcessorAsync;
    private final DocumentUploadClient documentUploadClient;

    public BulkLoanController(BulkLoanUploadService bulkLoanUploadService,
                              BulkLoanProcessorAsync bulkLoanProcessorAsync,
                              DocumentUploadClient documentUploadClient) {
        this.bulkLoanUploadService = bulkLoanUploadService;
        this.bulkLoanProcessorAsync = bulkLoanProcessorAsync;
        this.documentUploadClient = documentUploadClient;
    }

    @Operation(
            summary = "Bulk upload loans from Excel file",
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
            List<BulkLoanRequestModel> bulkLoanRequests = bulkLoanUploadService.processBulkUploadFileToBulkRequest(file, loanType);

            List<BulkLoanRequestModel> successfulRecords = new ArrayList<>();
            List<BulkLoanRequestModel> failedRecords = new ArrayList<>();

            for (BulkLoanRequestModel loan : bulkLoanRequests) {
                if ("FAILED".equals(loan.getValidationStatus())) {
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
            summary = "Upload loan template document",
            description = "Uploads a loan template document (CSV/Excel) to the document management service. " +
                    "The file is stored and a URL is returned for accessing the uploaded document.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Template uploaded successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ResponseBodyWrapperDto.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid file or parameters",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized - Invalid or missing access token",
                    content = @Content(mediaType = "application/json")
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error uploading document",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PostMapping(value = "/template/upload", consumes = "multipart/form-data")
    public ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponse>> uploadTemplate(
            @Parameter(
                    description = "Template file to upload (CSV or Excel)",
                    required = true,
                    content = @Content(mediaType = "application/octet-stream")
            )
            @RequestParam("file") MultipartFile file,
            @Parameter(description = "Storage provider name (e.g., AWS_S3)", required = true)
            @RequestParam("providerName") String providerName,
            @Parameter(description = "Type of document being uploaded", required = true)
            @RequestParam("documentType") String documentType,
            @Parameter(description = "Name of the service uploading the document", required = true)
            @RequestParam("serviceName") String serviceName,
            @Parameter(description = "Optional base64 encoded string of the file")
            @RequestParam(value = "base64String", required = false) String base64String) {
        try {
            log.info("Uploading template file: {} to document management service", file.getOriginalFilename());

            DocumentUploadResponse response = documentUploadClient.uploadDocument(
                    file,
                    providerName,
                    documentType,
                    serviceName,
                    base64String != null ? base64String : ""
            );

            log.info("Template uploaded successfully with id: {}", response.getData() != null ? response.getData().getId() : "N/A");

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), response));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error uploading template to document management service: {}", e.getMessage(), e);
            throw new BadRequestException("Error uploading document: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Approve or reject bulk uploaded loans",
            description = "Process approval or rejection for all loans in a bulk upload batch. " +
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
    public ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> bulkApprove(
            @Valid @RequestBody BulkLoanApprovalRequest request) {
        try {
            log.info("Processing bulk loan approval for batchId: {}, status: {}", request.getBatchId(), request.getStatus());

            BulkLoanApprovalResponse response = bulkLoanUploadService.processBulkLoanApproval(
                    request.getBatchId(),
                    request.getStatus()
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
            summary = "List bulk loan requests with pagination and search",
            description = "Retrieves a paginated list of bulk loan requests with optional search criteria. " +
                    "Supports filtering by batch ID, status, validation status, customer ID, account number, " +
                    "product name, loan type, date range, and general search term. " +
                    "When filtering by batchId, the response includes the batch summary.",
            security = @SecurityRequirement(name = "bearer-key")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Bulk loan requests retrieved successfully",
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
            @Parameter(description = "Sort field", example = "dateCreated")
            @RequestParam(defaultValue = "dateCreated") String sortBy,
            @Parameter(description = "Sort direction (ASC or DESC)", example = "DESC")
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @Parameter(description = "Batch ID to filter by (when provided, includes batch summary in response)")
            @RequestParam(required = false) String batchId,
            @Parameter(description = "Validation status (PENDING, FAILED, APPROVED)")
            @RequestParam(required = false) String validationStatus,
            @Parameter(description = "Loan status")
            @RequestParam(required = false) LoanStatus status,
            @Parameter(description = "Customer ID to filter by")
            @RequestParam(required = false) String customerId,
            @Parameter(description = "Account number to filter by")
            @RequestParam(required = false) String accountNumber,
            @Parameter(description = "Product name to filter by")
            @RequestParam(required = false) String productName,
            @Parameter(description = "Loan type name to filter by")
            @RequestParam(required = false) String loanTypeName,
            @Parameter(description = "Created date from (inclusive)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Created date to (inclusive)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @Parameter(description = "Search term for general text search")
            @RequestParam(required = false) String searchTerm) {
        try {
            Sort sort = Sort.by(Sort.Direction.fromString(sortDirection), sortBy);
            Pageable pageable = PageRequest.of(page, size, sort);

            BulkLoanSearchCriteria criteria = BulkLoanSearchCriteria.builder()
                    .batchId(batchId)
                    .validationStatus(validationStatus)
                    .status(status)
                    .customerId(customerId)
                    .accountNumber(accountNumber)
                    .productName(productName)
                    .loanTypeName(loanTypeName)
                    .dateFrom(dateFrom)
                    .dateTo(dateTo)
                    .searchTerm(searchTerm)
                    .build();

            BulkLoanPageResponse results = bulkLoanUploadService.searchBulkLoanRequests(criteria, pageable);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), results));
        } catch (Exception e) {
            log.error("Error listing bulk loan requests: {}", e.getMessage(), e);
            throw new BadRequestException("Error retrieving bulk loan requests: " + e.getMessage());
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

            BulkLoanRequestModel bulkLoanRequest = bulkLoanUploadService.getBulkLoanRequestById(requestId);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), bulkLoanRequest));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error retrieving bulk loan request: {}", e.getMessage(), e);
            throw new BadRequestException("Error retrieving bulk loan request: " + e.getMessage());
        }
    }

    @Operation(
            summary = "Get batch details by batch ID",
            description = "Retrieves the batch summary and all bulk loan requests in the batch. " +
                    "Returns comprehensive information including upload status, file details, and all loan items.",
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
            @PathVariable String batchId) {
        try {
            log.info("Retrieving batch details for batchId: {}", batchId);

            BulkLoanBatchResponse batchResponse = bulkLoanUploadService.getBatchByBatchId(batchId);

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), batchResponse));
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error retrieving batch details: {}", e.getMessage(), e);
            throw new BadRequestException("Error retrieving batch details: " + e.getMessage());
        }
    }

    private ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }
}

package co.peerless.seabaas.controller;


import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.dto.request.BulkLoanApprovalRequest;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.services.BulkLoanUploadAsyncProcessor;
import co.peerless.seabaas.services.BulkLoanUploadService;
import co.peerless.seabaas.services.LoanUploadService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;


@Tag(name = "Loan-Upload", description = "Loan Upload APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans-upload")
@Validated
@Slf4j
public class LoanUploadController {

    private final LoanUploadService service;
    private final BulkLoanUploadService bulkLoanUploadService;
    private final BulkLoanUploadAsyncProcessor bulkLoanUploadAsyncProcessor;
    private final DocumentUploadClient documentUploadClient;

    public LoanUploadController(LoanUploadService service,
                                BulkLoanUploadService bulkLoanUploadService,
                                BulkLoanUploadAsyncProcessor bulkLoanUploadAsyncProcessor,
                                DocumentUploadClient documentUploadClient) {
        this.service = service;
        this.bulkLoanUploadService = bulkLoanUploadService;
        this.bulkLoanUploadAsyncProcessor = bulkLoanUploadAsyncProcessor;
        this.documentUploadClient = documentUploadClient;
    }

    @Operation(
            summary = "Upload loans from Excel file",
            description = "Uploads an Excel file containing loan records for processing. " +
                    "The file is validated and processed synchronously."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "File uploaded and processed successfully",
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
                    responseCode = "500",
                    description = "Error processing Excel file",
                    content = @Content(mediaType = "application/json")
            )
    })
    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> uploadFile(
            @Parameter(
                    description = "Excel file (.xlsx, .xls) or CSV file containing loan records to upload",
                    required = true,
                    content = @Content(mediaType = "application/octet-stream")
            )
            @RequestParam("file") MultipartFile file) {
        try {
            List<LoanUploadModel> loanRequests = service.processFileAsync(file);
            service.processLoanRequests(loanRequests);
            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), LoanUploadResponse.builder()
                    .totalCount(loanRequests.size())
                    .successCount(loanRequests.size())
                    .failedCount(0)
                    .message("processing " + loanRequests.size() + " loan upload requests")
                    .failedRecords(new ArrayList<>())
                    .build()));
        } catch (BadRequestException e) {
            // Let BadRequestException propagate to return 400 status
            throw e;
        } catch (Exception e) {
            throw new ExcelProcessingException("Error processing Excel file: " + e.getMessage());
        }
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
    @PostMapping(value = "/bulk/upload", consumes = "multipart/form-data")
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
            List<LoanUploadModel> loanRequests = bulkLoanUploadService.processBulkUploadFile(file, loanType);

            List<LoanUploadModel> successfulRecords = new ArrayList<>();
            List<LoanUploadModel> failedRecords = new ArrayList<>();

            for (LoanUploadModel loan : loanRequests) {
                if ("FAILED".equals(loan.getValidationStatus())) {
                    failedRecords.add(loan);
                } else {
                    successfulRecords.add(loan);
                }
            }

            List<LoanUploadResponse.FailedLoanUpload> failedLoanUploads = new ArrayList<>();
            for (LoanUploadModel failed : failedRecords) {
                failedLoanUploads.add(LoanUploadResponse.FailedLoanUpload.builder()
                        .accountNumber(failed.getAcctNo())
                        .customerId(failed.getCustomerId() != null ? failed.getCustomerId().toString() : null)
                        .failureReason(failed.getFailureReason())
                        .build());
            }

            String message = String.format("Processed %d loan upload requests: %d successful, %d failed. Processing pending requests asynchronously in the background.",
                    loanRequests.size(), successfulRecords.size(), failedRecords.size());

            // Trigger async processing - this will not block the response
            // The processing happens in the background while the response is returned immediately
            try {
                bulkLoanUploadAsyncProcessor.processBulkLoanUploadRequestsAsync(loanRequests);
                log.info("Async processing initiated for {} loan requests", loanRequests.size());
            } catch (Exception e) {
                // Log error but don't fail the request - async processing can be retried later
                log.error("Failed to initiate async processing, but request will continue: {}", e.getMessage(), e);
            }

            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), LoanUploadResponse.builder()
                    .totalCount(loanRequests.size())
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

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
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
    @PostMapping("/bulk/approve")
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

}
package co.peerless.seabaas.controller;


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
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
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

    public LoanUploadController(LoanUploadService service,
                                BulkLoanUploadService bulkLoanUploadService,
                                BulkLoanUploadAsyncProcessor bulkLoanUploadAsyncProcessor) {
        this.service = service;
        this.bulkLoanUploadService = bulkLoanUploadService;
        this.bulkLoanUploadAsyncProcessor = bulkLoanUploadAsyncProcessor;
    }

    @PostMapping("/upload")
    public ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> uploadFile(@RequestParam("file") MultipartFile file) {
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


    @PostMapping("/bulk/upload")
    public ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> bulkUploadFile(
            @RequestParam("file") MultipartFile file,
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

}
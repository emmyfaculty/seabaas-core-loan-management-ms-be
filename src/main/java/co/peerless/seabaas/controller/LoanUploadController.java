package co.peerless.seabaas.controller;


import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.services.BulkLoanUploadService;
import co.peerless.seabaas.services.LoanUploadService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;


@Tag(name = "Loan-Upload", description = "Loan Upload APIs")
@CrossOrigin
@RestController
@RequestMapping("/api/v1/loans-upload")
@Validated
public class LoanUploadController {

    private final LoanUploadService service;
    private final BulkLoanUploadService bulkLoanUploadService;

    public LoanUploadController(LoanUploadService service, BulkLoanUploadService bulkLoanUploadService) {
        this.service = service;
        this.bulkLoanUploadService = bulkLoanUploadService;
    }

    @PostMapping("/upload")
    public ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            List<LoanUploadModel>  loanRequests =  service.processFileAsync(file);
            service.processLoanRequests(loanRequests);
            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), LoanUploadResponse.builder()
                    .count(loanRequests.size())
                    .message("processing " + loanRequests.size() + " loan upload requests")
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
            return ResponseEntity.ok(new ResponseBodyWrapperDto<>(createResponseStatusDto(), LoanUploadResponse.builder()
                    .count(loanRequests.size())
                    .message("processing " + loanRequests.size() + " loan upload requests")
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
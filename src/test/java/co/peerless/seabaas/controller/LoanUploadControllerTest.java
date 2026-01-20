package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.LoanUploadModel;
import co.peerless.seabaas.services.BulkLoanUploadAsyncProcessor;
import co.peerless.seabaas.services.BulkLoanUploadService;
import co.peerless.seabaas.services.LoanUploadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanUploadControllerTest {

    @Mock
    private LoanUploadService loanUploadService;

    @Mock
    private BulkLoanUploadService bulkLoanUploadService;

    @Mock
    private BulkLoanUploadAsyncProcessor bulkLoanUploadAsyncProcessor;

    @Mock
    private DocumentUploadClient documentUploadClient;

    @InjectMocks
    private LoanUploadController loanUploadController;

    private MultipartFile mockFile;

    @BeforeEach
    void setUp() {
        mockFile = new MockMultipartFile(
                "file",
                "loans.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "test content".getBytes()
        );
    }

    @Nested
    @DisplayName("Upload File Endpoint Tests")
    class UploadFileTests {

        @Test
        @DisplayName("Should successfully upload and process loan file")
        void uploadFile_Success() {
            List<LoanUploadModel> loanRequests = createMockLoanUploadModels(5);
            when(loanUploadService.processFileAsync(any(MultipartFile.class))).thenReturn(loanRequests);
            doNothing().when(loanUploadService).processLoanRequests(loanRequests);

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.uploadFile(mockFile);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            LoanUploadResponse data = response.getBody().getData();
            assertEquals(5, data.getTotalCount());
            assertEquals(5, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getMessage().contains("processing 5 loan upload requests"));
            assertTrue(data.getFailedRecords().isEmpty());

            verify(loanUploadService).processFileAsync(mockFile);
            verify(loanUploadService).processLoanRequests(loanRequests);
        }

        @Test
        @DisplayName("Should throw BadRequestException when validation fails")
        void uploadFile_BadRequest() {
            BadRequestException exception = new BadRequestException("Invalid file format");
            when(loanUploadService.processFileAsync(any(MultipartFile.class))).thenThrow(exception);

            assertThrows(BadRequestException.class, () -> loanUploadController.uploadFile(mockFile));

            verify(loanUploadService).processFileAsync(mockFile);
            verify(loanUploadService, never()).processLoanRequests(any());
        }

        @Test
        @DisplayName("Should throw ExcelProcessingException for general errors")
        void uploadFile_ExcelProcessingError() {
            when(loanUploadService.processFileAsync(any(MultipartFile.class)))
                    .thenThrow(new RuntimeException("Unexpected error"));

            ExcelProcessingException thrown = assertThrows(ExcelProcessingException.class,
                    () -> loanUploadController.uploadFile(mockFile));

            assertTrue(thrown.getMessage().contains("Error processing Excel file"));
            verify(loanUploadService).processFileAsync(mockFile);
        }
    }

    @Nested
    @DisplayName("Bulk Upload File Endpoint Tests")
    class BulkUploadFileTests {

        @Test
        @DisplayName("Should successfully bulk upload with all records passing validation")
        void bulkUploadFile_AllSuccess() {
            List<LoanUploadModel> loanRequests = createMockLoanUploadModels(3);
            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenReturn(loanRequests);
            doNothing().when(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            LoanUploadResponse data = response.getBody().getData();
            assertEquals(3, data.getTotalCount());
            assertEquals(3, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getFailedRecords().isEmpty());

            verify(bulkLoanUploadService).processBulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);
            verify(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(loanRequests);
        }

        @Test
        @DisplayName("Should successfully bulk upload with some failed records")
        void bulkUploadFile_PartialSuccess() {
            List<LoanUploadModel> loanRequests = new ArrayList<>();

            LoanUploadModel successLoan1 = createMockLoanUploadModel("SUCCESS");
            LoanUploadModel successLoan2 = createMockLoanUploadModel("SUCCESS");
            LoanUploadModel failedLoan = createMockLoanUploadModel("FAILED");
            failedLoan.setAcctNo("ACC001");
            failedLoan.setCustomerId(UUID.randomUUID());
            failedLoan.setFailureReason("Invalid account number");

            loanRequests.add(successLoan1);
            loanRequests.add(successLoan2);
            loanRequests.add(failedLoan);

            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenReturn(loanRequests);
            doNothing().when(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.bulkUploadFile(mockFile, null);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());

            LoanUploadResponse data = response.getBody().getData();
            assertEquals(3, data.getTotalCount());
            assertEquals(2, data.getSuccessCount());
            assertEquals(1, data.getFailedCount());
            assertEquals(1, data.getFailedRecords().size());

            LoanUploadResponse.FailedLoanUpload failedRecord = data.getFailedRecords().get(0);
            assertEquals("ACC001", failedRecord.getAccountNumber());
            assertEquals("Invalid account number", failedRecord.getFailureReason());

            verify(bulkLoanUploadService).processBulkUploadFile(mockFile, null);
            verify(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(loanRequests);
        }

        @Test
        @DisplayName("Should successfully bulk upload with all records failing validation")
        void bulkUploadFile_AllFailed() {
            List<LoanUploadModel> loanRequests = new ArrayList<>();

            for (int i = 0; i < 3; i++) {
                LoanUploadModel failedLoan = createMockLoanUploadModel("FAILED");
                failedLoan.setAcctNo("ACC00" + i);
                failedLoan.setFailureReason("Validation error " + i);
                loanRequests.add(failedLoan);
            }

            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenReturn(loanRequests);
            doNothing().when(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertEquals(3, data.getTotalCount());
            assertEquals(0, data.getSuccessCount());
            assertEquals(3, data.getFailedCount());
            assertEquals(3, data.getFailedRecords().size());
        }

        @Test
        @DisplayName("Should handle async processor failure gracefully")
        void bulkUploadFile_AsyncProcessorFailure() {
            List<LoanUploadModel> loanRequests = createMockLoanUploadModels(2);
            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenReturn(loanRequests);
            doThrow(new RuntimeException("Async processing failed"))
                    .when(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(2, response.getBody().getData().getTotalCount());

            verify(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(loanRequests);
        }

        @Test
        @DisplayName("Should throw BadRequestException when validation fails")
        void bulkUploadFile_BadRequest() {
            BadRequestException exception = new BadRequestException("Invalid file format");
            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenThrow(exception);

            assertThrows(BadRequestException.class,
                    () -> loanUploadController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL));

            verify(bulkLoanUploadService).processBulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);
            verify(bulkLoanUploadAsyncProcessor, never()).processBulkLoanUploadRequestsAsync(any());
        }

        @Test
        @DisplayName("Should throw ExcelProcessingException for general errors")
        void bulkUploadFile_ExcelProcessingError() {
            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenThrow(new RuntimeException("Unexpected error"));

            ExcelProcessingException thrown = assertThrows(ExcelProcessingException.class,
                    () -> loanUploadController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL));

            assertTrue(thrown.getMessage().contains("Error processing Excel file"));
        }

        @Test
        @DisplayName("Should handle null customerId in failed records")
        void bulkUploadFile_NullCustomerId() {
            List<LoanUploadModel> loanRequests = new ArrayList<>();
            LoanUploadModel failedLoan = createMockLoanUploadModel("FAILED");
            failedLoan.setAcctNo("ACC001");
            failedLoan.setCustomerId(null);
            failedLoan.setFailureReason("Customer not found");
            loanRequests.add(failedLoan);

            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenReturn(loanRequests);
            doNothing().when(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.bulkUploadFile(mockFile, null);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertEquals(1, data.getFailedRecords().size());
            assertNull(data.getFailedRecords().get(0).getCustomerId());
        }

        @Test
        @DisplayName("Should handle empty loan list")
        void bulkUploadFile_EmptyList() {
            List<LoanUploadModel> emptyList = new ArrayList<>();
            when(bulkLoanUploadService.processBulkUploadFile(any(MultipartFile.class), any()))
                    .thenReturn(emptyList);
            doNothing().when(bulkLoanUploadAsyncProcessor).processBulkLoanUploadRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    loanUploadController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertEquals(0, data.getTotalCount());
            assertEquals(0, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getFailedRecords().isEmpty());
        }
    }

    @Nested
    @DisplayName("Response Status Tests")
    class ResponseStatusTests {

        @Test
        @DisplayName("Should create correct response status DTO")
        void createResponseStatusDto_Success() {
            var status = loanUploadController.createResponseStatusDto();

            assertNotNull(status);
            assertEquals("0", status.getStatusCode());
            assertEquals("Success", status.getStatusDesc());
        }
    }

    @Nested
    @DisplayName("Template Upload Endpoint Tests")
    class TemplateUploadTests {

        private MultipartFile templateFile;

        @BeforeEach
        void setUp() {
            templateFile = new MockMultipartFile(
                    "file",
                    "Bulk Loan Booking Template.csv",
                    "text/csv",
                    "Account number,Customer id,Loan product id".getBytes()
            );
        }

        @Test
        @DisplayName("Should successfully upload template to document management service")
        void uploadTemplate_Success() {
            DocumentUploadResponse.DocumentData documentData = DocumentUploadResponse.DocumentData.builder()
                    .id("81318176-6841-4d92-8ce2-75ccbfb8a6ed")
                    .key("mandate/b6fd9f8e-0933-4edb-8dde-3a7c73b87a31.csv")
                    .fileName("b6fd9f8e-0933-4edb-8dde-3a7c73b87a31.csv")
                    .originalFilename("Bulk Loan Booking Template.csv")
                    .documentType("Others")
                    .providerName("AWS_S3")
                    .serviceName("loan management")
                    .url("https://develop-document-management.core.bepeerless.co/api/v1/docs/view/81318176-6841-4d92-8ce2-75ccbfb8a6ed")
                    .build();

            DocumentUploadResponse mockResponse = DocumentUploadResponse.builder()
                    .success(true)
                    .message("File uploaded successfully")
                    .data(documentData)
                    .build();

            when(documentUploadClient.uploadDocument(any(), any(), any(), any(), any()))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponse>> response =
                    loanUploadController.uploadTemplate(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            DocumentUploadResponse data = response.getBody().getData();
            assertTrue(data.isSuccess());
            assertEquals("File uploaded successfully", data.getMessage());
            assertNotNull(data.getData());
            assertEquals("81318176-6841-4d92-8ce2-75ccbfb8a6ed", data.getData().getId());
            assertEquals("Bulk Loan Booking Template.csv", data.getData().getOriginalFilename());
            assertEquals("AWS_S3", data.getData().getProviderName());

            verify(documentUploadClient).uploadDocument(
                    eq(templateFile),
                    eq("AWS_S3"),
                    eq("Others"),
                    eq("loan management"),
                    eq("")
            );
        }

        @Test
        @DisplayName("Should successfully upload template with base64String")
        void uploadTemplate_WithBase64String() {
            DocumentUploadResponse mockResponse = DocumentUploadResponse.builder()
                    .success(true)
                    .message("File uploaded successfully")
                    .data(DocumentUploadResponse.DocumentData.builder()
                            .id("test-id")
                            .build())
                    .build();

            when(documentUploadClient.uploadDocument(any(), any(), any(), any(), any()))
                    .thenReturn(mockResponse);

            String base64String = "SGVsbG8gV29ybGQ=";

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponse>> response =
                    loanUploadController.uploadTemplate(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            base64String
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());

            verify(documentUploadClient).uploadDocument(
                    eq(templateFile),
                    eq("AWS_S3"),
                    eq("Others"),
                    eq("loan management"),
                    eq(base64String)
            );
        }

        @Test
        @DisplayName("Should throw BadRequestException when document upload fails")
        void uploadTemplate_DocumentUploadFailure() {
            when(documentUploadClient.uploadDocument(any(), any(), any(), any(), any()))
                    .thenThrow(new RuntimeException("Connection refused"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> loanUploadController.uploadTemplate(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            null
                    ));

            assertTrue(thrown.getMessage().contains("Error uploading document"));
            verify(documentUploadClient).uploadDocument(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should propagate BadRequestException from feign client")
        void uploadTemplate_FeignBadRequest() {
            BadRequestException exception = new BadRequestException("Invalid document type");
            when(documentUploadClient.uploadDocument(any(), any(), any(), any(), any()))
                    .thenThrow(exception);

            assertThrows(BadRequestException.class,
                    () -> loanUploadController.uploadTemplate(
                            templateFile,
                            "AWS_S3",
                            "InvalidType",
                            "loan management",
                            null
                    ));
        }

        @Test
        @DisplayName("Should handle null response data gracefully")
        void uploadTemplate_NullResponseData() {
            DocumentUploadResponse mockResponse = DocumentUploadResponse.builder()
                    .success(true)
                    .message("File uploaded successfully")
                    .data(null)
                    .build();

            when(documentUploadClient.uploadDocument(any(), any(), any(), any(), any()))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<DocumentUploadResponse>> response =
                    loanUploadController.uploadTemplate(
                            templateFile,
                            "AWS_S3",
                            "Others",
                            "loan management",
                            null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertTrue(response.getBody().getData().isSuccess());
            assertNull(response.getBody().getData().getData());
        }
    }

    private List<LoanUploadModel> createMockLoanUploadModels(int count) {
        List<LoanUploadModel> models = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            models.add(createMockLoanUploadModel("SUCCESS"));
        }
        return models;
    }

    private LoanUploadModel createMockLoanUploadModel(String validationStatus) {
        LoanUploadModel model = new LoanUploadModel();
        model.setId(UUID.randomUUID());
        model.setAcctNo("ACC" + UUID.randomUUID().toString().substring(0, 8));
        model.setValidationStatus(validationStatus);
        model.setPrincipal(10000.0);
        model.setInterestRate(5.5);
        model.setTenorValue(12);
        model.setTenorPeriod("MONTHS");
        return model;
    }
}

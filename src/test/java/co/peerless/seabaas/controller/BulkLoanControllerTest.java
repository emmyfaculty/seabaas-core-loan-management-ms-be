package co.peerless.seabaas.controller;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.dto.request.BulkLoanApprovalRequest;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.services.BulkLoanProcessorAsync;
import co.peerless.seabaas.services.BulkLoanUploadService;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BulkLoanControllerTest {

    @Mock
    private BulkLoanUploadService bulkLoanUploadService;

    @Mock
    private BulkLoanProcessorAsync bulkLoanProcessorAsync;

    @Mock
    private DocumentUploadClient documentUploadClient;

    @InjectMocks
    private BulkLoanController bulkLoanController;

    private MultipartFile mockFile;

    @BeforeEach
    void setUp() {
        mockFile = new MockMultipartFile(
                "file",
                "loans.csv",
                "text/csv",
                "test content".getBytes()
        );
    }

    @Nested
    @DisplayName("Bulk Upload File Endpoint Tests")
    class BulkUploadFileTests {

        @Test
        @DisplayName("Should successfully bulk upload with all records passing validation")
        void bulkUploadFile_AllSuccess() {
            List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequestModels(3);
            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            LoanUploadResponse data = response.getBody().getData();
            assertEquals(3, data.getTotalCount());
            assertEquals(3, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getFailedRecords().isEmpty());

            verify(bulkLoanUploadService).processBulkUploadFileToBulkRequest(mockFile, LoanTypesEnum.INDIVIDUAL);
            verify(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(bulkLoanRequests);
        }

        @Test
        @DisplayName("Should successfully bulk upload with some failed records")
        void bulkUploadFile_PartialSuccess() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();

            BulkLoanRequestModel successLoan1 = createMockBulkLoanRequestModel("PENDING");
            BulkLoanRequestModel successLoan2 = createMockBulkLoanRequestModel("PENDING");
            BulkLoanRequestModel failedLoan = createMockBulkLoanRequestModel("FAILED");
            failedLoan.setAcctNo("ACC001");
            failedLoan.setCustomerId("cust-123");
            failedLoan.setFailureReason("Invalid account number");

            bulkLoanRequests.add(successLoan1);
            bulkLoanRequests.add(successLoan2);
            bulkLoanRequests.add(failedLoan);

            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, null);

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

            verify(bulkLoanUploadService).processBulkUploadFileToBulkRequest(mockFile, null);
            verify(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(bulkLoanRequests);
        }

        @Test
        @DisplayName("Should successfully bulk upload with all records failing validation")
        void bulkUploadFile_AllFailed() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();

            for (int i = 0; i < 3; i++) {
                BulkLoanRequestModel failedLoan = createMockBulkLoanRequestModel("FAILED");
                failedLoan.setAcctNo("ACC00" + i);
                failedLoan.setFailureReason("Validation error " + i);
                bulkLoanRequests.add(failedLoan);
            }

            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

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
            List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequestModels(2);
            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doThrow(new RuntimeException("Async processing failed"))
                    .when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(2, response.getBody().getData().getTotalCount());

            verify(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(bulkLoanRequests);
        }

        @Test
        @DisplayName("Should throw BadRequestException when validation fails")
        void bulkUploadFile_BadRequest() {
            BadRequestException exception = new BadRequestException("Invalid file format");
            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenThrow(exception);

            assertThrows(BadRequestException.class,
                    () -> bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL));

            verify(bulkLoanUploadService).processBulkUploadFileToBulkRequest(mockFile, LoanTypesEnum.INDIVIDUAL);
            verify(bulkLoanProcessorAsync, never()).processBulkLoanRequestsAsync(any());
        }

        @Test
        @DisplayName("Should throw ExcelProcessingException for general errors")
        void bulkUploadFile_ExcelProcessingError() {
            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenThrow(new RuntimeException("Unexpected error"));

            ExcelProcessingException thrown = assertThrows(ExcelProcessingException.class,
                    () -> bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL));

            assertTrue(thrown.getMessage().contains("Error processing Excel file"));
        }

        @Test
        @DisplayName("Should handle null customerId in failed records")
        void bulkUploadFile_NullCustomerId() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();
            BulkLoanRequestModel failedLoan = createMockBulkLoanRequestModel("FAILED");
            failedLoan.setAcctNo("ACC001");
            failedLoan.setCustomerId(null);
            failedLoan.setFailureReason("Customer not found");
            bulkLoanRequests.add(failedLoan);

            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, null);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertEquals(1, data.getFailedRecords().size());
            assertNull(data.getFailedRecords().get(0).getCustomerId());
        }

        @Test
        @DisplayName("Should handle empty loan list")
        void bulkUploadFile_EmptyList() {
            List<BulkLoanRequestModel> emptyList = new ArrayList<>();
            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(emptyList);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertEquals(0, data.getTotalCount());
            assertEquals(0, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getFailedRecords().isEmpty());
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
                    bulkLoanController.uploadTemplate(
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
                    bulkLoanController.uploadTemplate(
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
                    () -> bulkLoanController.uploadTemplate(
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
                    () -> bulkLoanController.uploadTemplate(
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
                    bulkLoanController.uploadTemplate(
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

    @Nested
    @DisplayName("Bulk Approve Endpoint Tests")
    class BulkApproveTests {

        @Test
        @DisplayName("Should successfully approve bulk loans")
        void bulkApprove_Success() {
            BulkLoanApprovalRequest request = new BulkLoanApprovalRequest();
            request.setBatchId("batch-123");
            request.setStatus("APPROVE");

            BulkLoanApprovalResponse mockResponse = BulkLoanApprovalResponse.builder()
                    .batchId("batch-123")
                    .totalCount(5)
                    .approvedCount(5)
                    .failedCount(0)
                    .message("Processed 5 bulk loan requests: 5 approved, 0 failed")
                    .build();

            when(bulkLoanUploadService.processBulkLoanApproval("batch-123", "APPROVE"))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> response =
                    bulkLoanController.bulkApprove(request);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            BulkLoanApprovalResponse data = response.getBody().getData();
            assertEquals("batch-123", data.getBatchId());
            assertEquals(5, data.getTotalCount());
            assertEquals(5, data.getApprovedCount());
            assertEquals(0, data.getFailedCount());

            verify(bulkLoanUploadService).processBulkLoanApproval("batch-123", "APPROVE");
        }

        @Test
        @DisplayName("Should successfully reject bulk loans")
        void bulkApprove_Reject() {
            BulkLoanApprovalRequest request = new BulkLoanApprovalRequest();
            request.setBatchId("batch-456");
            request.setStatus("REJECT");

            BulkLoanApprovalResponse mockResponse = BulkLoanApprovalResponse.builder()
                    .batchId("batch-456")
                    .totalCount(3)
                    .approvedCount(0)
                    .failedCount(3)
                    .message("Processed 3 bulk loan requests: 0 approved, 3 failed")
                    .build();

            when(bulkLoanUploadService.processBulkLoanApproval("batch-456", "REJECT"))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> response =
                    bulkLoanController.bulkApprove(request);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            BulkLoanApprovalResponse data = response.getBody().getData();
            assertEquals(0, data.getApprovedCount());
            assertEquals(3, data.getFailedCount());

            verify(bulkLoanUploadService).processBulkLoanApproval("batch-456", "REJECT");
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void bulkApprove_BatchNotFound() {
            BulkLoanApprovalRequest request = new BulkLoanApprovalRequest();
            request.setBatchId("invalid-batch");
            request.setStatus("APPROVE");

            when(bulkLoanUploadService.processBulkLoanApproval("invalid-batch", "APPROVE"))
                    .thenThrow(new BadRequestException("Batch not found with ID: invalid-batch"));

            assertThrows(BadRequestException.class, () -> bulkLoanController.bulkApprove(request));

            verify(bulkLoanUploadService).processBulkLoanApproval("invalid-batch", "APPROVE");
        }

        @Test
        @DisplayName("Should handle unexpected errors")
        void bulkApprove_UnexpectedError() {
            BulkLoanApprovalRequest request = new BulkLoanApprovalRequest();
            request.setBatchId("batch-789");
            request.setStatus("APPROVE");

            when(bulkLoanUploadService.processBulkLoanApproval("batch-789", "APPROVE"))
                    .thenThrow(new RuntimeException("Database connection failed"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.bulkApprove(request));

            assertTrue(thrown.getMessage().contains("Error processing bulk approval"));
        }
    }

    @Nested
    @DisplayName("Response Status Tests")
    class ResponseStatusTests {

        @Test
        @DisplayName("Should return correct response status in bulk upload response")
        void responseStatus_InBulkUploadResponse() {
            List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequestModels(1);
            when(bulkLoanUploadService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }
    }

    private List<BulkLoanRequestModel> createMockBulkLoanRequestModels(int count) {
        List<BulkLoanRequestModel> models = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            models.add(createMockBulkLoanRequestModel("PENDING"));
        }
        return models;
    }

    private BulkLoanRequestModel createMockBulkLoanRequestModel(String validationStatus) {
        BulkLoanRequestModel model = new BulkLoanRequestModel();
        model.setRequestId(UUID.randomUUID());
        model.setAcctNo("ACC" + UUID.randomUUID().toString().substring(0, 8));
        model.setValidationStatus(validationStatus);
        model.setPrincipal(BigDecimal.valueOf(10000.0));
        model.setInterestRate(BigDecimal.valueOf(5.5));
        model.setTenorValue(12);
        model.setCustomerId("customer-" + UUID.randomUUID().toString().substring(0, 8));
        return model;
    }
}

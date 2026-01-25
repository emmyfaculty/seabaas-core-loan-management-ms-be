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
import co.peerless.seabaas.enums.LoanStatus;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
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

    @Nested
    @DisplayName("List Bulk Loan Requests Endpoint Tests")
    class ListBulkLoanRequestsTests {

        @Test
        @DisplayName("Should successfully list bulk loan requests with default pagination")
        void listBulkLoanRequests_Success() {
            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(5);
            Page<BulkLoanRequestModel> page = new PageImpl<>(items, PageRequest.of(0, 20), 5);

            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .summary(null)
                    .items(page)
                    .build();

            when(bulkLoanUploadService.searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(
                            0, 20, "dateCreated", "DESC",
                            null, null, null, null, null, null, null, null, null, null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());
            assertEquals(5, response.getBody().getData().getItems().getContent().size());
            assertNull(response.getBody().getData().getSummary());

            verify(bulkLoanUploadService).searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class));
        }

        @Test
        @DisplayName("Should list bulk loan requests with batch ID and include summary")
        void listBulkLoanRequests_WithBatchId() {
            String batchId = "batch-123";
            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(3);
            Page<BulkLoanRequestModel> page = new PageImpl<>(items, PageRequest.of(0, 20), 3);

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(3)
                    .successfulCount(2)
                    .failedCount(1)
                    .totalAmount(BigDecimal.valueOf(30000))
                    .status("VALIDATED")
                    .build();

            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .summary(summary)
                    .items(page)
                    .build();

            when(bulkLoanUploadService.searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(
                            0, 20, "dateCreated", "DESC",
                            batchId, null, null, null, null, null, null, null, null, null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody().getData().getSummary());
            assertEquals(batchId, response.getBody().getData().getSummary().getBatchId());
            assertEquals(3, response.getBody().getData().getSummary().getTotalCount());
        }

        @Test
        @DisplayName("Should list bulk loan requests with search criteria filters")
        void listBulkLoanRequests_WithFilters() {
            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(2);
            Page<BulkLoanRequestModel> page = new PageImpl<>(items, PageRequest.of(0, 10), 2);

            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .summary(null)
                    .items(page)
                    .build();

            when(bulkLoanUploadService.searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(
                            0, 10, "dateCreated", "ASC",
                            null, "PENDING", LoanStatus.PENDING_APPROVAL, "customer-123",
                            "ACC001", "Product A", "INDIVIDUAL",
                            LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), "search term"
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(2, response.getBody().getData().getItems().getContent().size());

            verify(bulkLoanUploadService).searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class));
        }

        @Test
        @DisplayName("Should return empty page when no results found")
        void listBulkLoanRequests_EmptyResults() {
            Page<BulkLoanRequestModel> emptyPage = new PageImpl<>(new ArrayList<>(), PageRequest.of(0, 20), 0);

            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .summary(null)
                    .items(emptyPage)
                    .build();

            when(bulkLoanUploadService.searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(
                            0, 20, "dateCreated", "DESC",
                            null, null, null, null, null, null, null, null, null, null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertTrue(response.getBody().getData().getItems().getContent().isEmpty());
            assertEquals(0, response.getBody().getData().getItems().getTotalElements());
        }

        @Test
        @DisplayName("Should throw BadRequestException on service error")
        void listBulkLoanRequests_ServiceError() {
            when(bulkLoanUploadService.searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class)))
                    .thenThrow(new RuntimeException("Database error"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.listBulkLoanRequests(
                            0, 20, "dateCreated", "DESC",
                            null, null, null, null, null, null, null, null, null, null
                    ));

            assertTrue(thrown.getMessage().contains("Error retrieving bulk loan requests"));
        }

        @Test
        @DisplayName("Should handle custom pagination and sorting")
        void listBulkLoanRequests_CustomPaginationAndSorting() {
            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(5);
            Page<BulkLoanRequestModel> page = new PageImpl<>(items, PageRequest.of(2, 5, Sort.by(Sort.Direction.ASC, "principal")), 15);

            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .summary(null)
                    .items(page)
                    .build();

            when(bulkLoanUploadService.searchBulkLoanRequests(any(BulkLoanSearchCriteria.class), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(
                            2, 5, "principal", "ASC",
                            null, null, null, null, null, null, null, null, null, null
                    );

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(5, response.getBody().getData().getItems().getContent().size());
            assertEquals(15, response.getBody().getData().getItems().getTotalElements());
            assertEquals(2, response.getBody().getData().getItems().getNumber());
        }
    }

    @Nested
    @DisplayName("Get Bulk Loan Request By ID Endpoint Tests")
    class GetBulkLoanRequestByIdTests {

        @Test
        @DisplayName("Should successfully retrieve bulk loan request by ID")
        void getBulkLoanRequestById_Success() {
            UUID requestId = UUID.randomUUID();
            BulkLoanRequestModel mockRequest = createMockBulkLoanRequestModel("PENDING");
            mockRequest.setRequestId(requestId);

            when(bulkLoanUploadService.getBulkLoanRequestById(requestId))
                    .thenReturn(mockRequest);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanRequestModel>> response =
                    bulkLoanController.getBulkLoanRequestById(requestId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());
            assertEquals(requestId, response.getBody().getData().getRequestId());

            verify(bulkLoanUploadService).getBulkLoanRequestById(requestId);
        }

        @Test
        @DisplayName("Should throw BadRequestException when request not found")
        void getBulkLoanRequestById_NotFound() {
            UUID requestId = UUID.randomUUID();

            when(bulkLoanUploadService.getBulkLoanRequestById(requestId))
                    .thenThrow(new BadRequestException("Bulk loan request not found with ID: " + requestId));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBulkLoanRequestById(requestId));

            assertTrue(thrown.getMessage().contains("Bulk loan request not found"));
            verify(bulkLoanUploadService).getBulkLoanRequestById(requestId);
        }

        @Test
        @DisplayName("Should handle unexpected service errors")
        void getBulkLoanRequestById_UnexpectedError() {
            UUID requestId = UUID.randomUUID();

            when(bulkLoanUploadService.getBulkLoanRequestById(requestId))
                    .thenThrow(new RuntimeException("Database connection failed"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBulkLoanRequestById(requestId));

            assertTrue(thrown.getMessage().contains("Error retrieving bulk loan request"));
        }

        @Test
        @DisplayName("Should return correct response status")
        void getBulkLoanRequestById_CorrectResponseStatus() {
            UUID requestId = UUID.randomUUID();
            BulkLoanRequestModel mockRequest = createMockBulkLoanRequestModel("APPROVED");
            mockRequest.setRequestId(requestId);

            when(bulkLoanUploadService.getBulkLoanRequestById(requestId))
                    .thenReturn(mockRequest);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanRequestModel>> response =
                    bulkLoanController.getBulkLoanRequestById(requestId);

            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }
    }

    @Nested
    @DisplayName("Get Batch By Batch ID Endpoint Tests")
    class GetBatchByBatchIdTests {

        @Test
        @DisplayName("Should successfully retrieve batch details by batch ID")
        void getBatchByBatchId_Success() {
            String batchId = "batch-123-456";

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(10)
                    .successfulCount(8)
                    .failedCount(2)
                    .totalAmount(BigDecimal.valueOf(100000))
                    .status("VALIDATED")
                    .loanType("INDIVIDUAL")
                    .fileName("bulk_loans.csv")
                    .createdBy("test-user")
                    .createdAt(new Timestamp(System.currentTimeMillis()))
                    .build();

            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(10);

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(items)
                    .build();

            when(bulkLoanUploadService.getBatchByBatchId(batchId))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            BulkLoanBatchResponse data = response.getBody().getData();
            assertNotNull(data.getSummary());
            assertEquals(batchId, data.getSummary().getBatchId());
            assertEquals(10, data.getSummary().getTotalCount());
            assertEquals(8, data.getSummary().getSuccessfulCount());
            assertEquals(2, data.getSummary().getFailedCount());
            assertEquals(10, data.getItems().size());

            verify(bulkLoanUploadService).getBatchByBatchId(batchId);
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void getBatchByBatchId_NotFound() {
            String batchId = "invalid-batch-id";

            when(bulkLoanUploadService.getBatchByBatchId(batchId))
                    .thenThrow(new BadRequestException("Batch not found with ID: " + batchId));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBatchByBatchId(batchId));

            assertTrue(thrown.getMessage().contains("Batch not found"));
            verify(bulkLoanUploadService).getBatchByBatchId(batchId);
        }

        @Test
        @DisplayName("Should handle unexpected service errors")
        void getBatchByBatchId_UnexpectedError() {
            String batchId = "batch-789";

            when(bulkLoanUploadService.getBatchByBatchId(batchId))
                    .thenThrow(new RuntimeException("Database error"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBatchByBatchId(batchId));

            assertTrue(thrown.getMessage().contains("Error retrieving batch details"));
        }

        @Test
        @DisplayName("Should return batch with all failed records")
        void getBatchByBatchId_AllFailed() {
            String batchId = "batch-all-failed";

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(5)
                    .successfulCount(0)
                    .failedCount(5)
                    .totalAmount(BigDecimal.ZERO)
                    .status("FAILED")
                    .build();

            List<BulkLoanRequestModel> failedItems = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                BulkLoanRequestModel failed = createMockBulkLoanRequestModel("FAILED");
                failed.setFailureReason("Validation error " + i);
                failedItems.add(failed);
            }

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(failedItems)
                    .build();

            when(bulkLoanUploadService.getBatchByBatchId(batchId))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            BulkLoanBatchResponse data = response.getBody().getData();
            assertEquals(0, data.getSummary().getSuccessfulCount());
            assertEquals(5, data.getSummary().getFailedCount());
            assertEquals("FAILED", data.getSummary().getStatus());
        }

        @Test
        @DisplayName("Should return batch with empty items list")
        void getBatchByBatchId_EmptyItems() {
            String batchId = "batch-empty";

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(0)
                    .successfulCount(0)
                    .failedCount(0)
                    .status("PROCESSING")
                    .build();

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(new ArrayList<>())
                    .build();

            when(bulkLoanUploadService.getBatchByBatchId(batchId))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            BulkLoanBatchResponse data = response.getBody().getData();
            assertTrue(data.getItems().isEmpty());
            assertEquals(0, data.getSummary().getTotalCount());
        }

        @Test
        @DisplayName("Should return correct response status")
        void getBatchByBatchId_CorrectResponseStatus() {
            String batchId = "batch-status-test";

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(1)
                    .build();

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(createMockBulkLoanRequestModels(1))
                    .build();

            when(bulkLoanUploadService.getBatchByBatchId(batchId))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId);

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

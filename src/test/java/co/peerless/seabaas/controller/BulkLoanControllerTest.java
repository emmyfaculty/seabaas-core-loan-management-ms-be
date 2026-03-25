package co.peerless.seabaas.controller;

import co.peerless.seabaas.dto.request.BulkLoanApprovalRequest;
import co.peerless.seabaas.dto.request.BulkLoanReviewRequest;
import co.peerless.seabaas.dto.request.BulkLoanSearchCriteria;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.BulkLoanBatchResponse;
import co.peerless.seabaas.dto.response.BulkLoanPageResponse;
import co.peerless.seabaas.dto.response.BulkUploadStatsResponse;
import co.peerless.seabaas.dto.response.LoanUploadResponse;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.services.BulkLoanProcessorAsync;
import co.peerless.seabaas.services.BulkLoanService;
import co.peerless.seabaas.util.CommonUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BulkLoanControllerTest {

    @Mock
    private BulkLoanService bulkLoanService;

    @Mock
    private BulkLoanProcessorAsync bulkLoanProcessorAsync;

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
            UserProfileDto currentUserProfile = createMockUserProfile();
            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any(), any());

            try (var commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(currentUserProfile);

                ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                        bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());
                assertNotNull(response.getBody().getData());

                LoanUploadResponse data = response.getBody().getData();
                assertNotNull(data.getBatchId());
                assertEquals(3, data.getTotalCount());
                assertEquals(3, data.getSuccessCount());
                assertEquals(0, data.getFailedCount());
                assertTrue(data.getFailedRecords().isEmpty());
            }

            verify(bulkLoanService).processBulkUploadFileToBulkRequest(mockFile, LoanTypesEnum.INDIVIDUAL);
            verify(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(bulkLoanRequests, currentUserProfile);
        }

        @Test
        @DisplayName("Should successfully bulk upload with some failed records")
        void bulkUploadFile_PartialSuccess() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();

            String batchId = "test-batch-001";
            BulkLoanRequestModel successLoan1 = createMockBulkLoanRequestModel("PENDING");
            successLoan1.setBatchId(batchId);
            BulkLoanRequestModel successLoan2 = createMockBulkLoanRequestModel("PENDING");
            successLoan2.setBatchId(batchId);
            BulkLoanRequestModel failedLoan = createMockBulkLoanRequestModel("FAILED");
            failedLoan.setBatchId(batchId);
            failedLoan.setAcctNo("ACC001");
            failedLoan.setCustomerId("cust-123");
            failedLoan.setFailureReason("Invalid account number");

            bulkLoanRequests.add(successLoan1);
            bulkLoanRequests.add(successLoan2);
            bulkLoanRequests.add(failedLoan);

            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any(), any());

            try (var commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(createMockUserProfile());

                ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                        bulkLoanController.bulkUploadFile(mockFile, null);

                assertEquals(HttpStatus.OK, response.getStatusCode());
                assertNotNull(response.getBody());

                LoanUploadResponse data = response.getBody().getData();
                assertEquals("test-batch-001", data.getBatchId());
                assertEquals(3, data.getTotalCount());
                assertEquals(2, data.getSuccessCount());
                assertEquals(1, data.getFailedCount());
                assertEquals(1, data.getFailedRecords().size());

                LoanUploadResponse.FailedLoanUpload failedRecord = data.getFailedRecords().get(0);
                assertEquals("ACC001", failedRecord.getAccountNumber());
                assertEquals("Invalid account number", failedRecord.getFailureReason());
            }

            verify(bulkLoanService).processBulkUploadFileToBulkRequest(mockFile, null);
            verify(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(eq(bulkLoanRequests), any(UserProfileDto.class));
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

            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any(), any());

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
            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doThrow(new RuntimeException("Async processing failed"))
                    .when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any(), any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(2, response.getBody().getData().getTotalCount());

            verify(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(eq(bulkLoanRequests), isNull());
        }

        @Test
        @DisplayName("Should throw BadRequestException when validation fails")
        void bulkUploadFile_BadRequest() {
            BadRequestException exception = new BadRequestException("Invalid file format");
            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenThrow(exception);

            assertThrows(BadRequestException.class,
                    () -> bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL));

            verify(bulkLoanService).processBulkUploadFileToBulkRequest(mockFile, LoanTypesEnum.INDIVIDUAL);
            verify(bulkLoanProcessorAsync, never()).processBulkLoanRequestsAsync(any(), any());
        }

        @Test
        @DisplayName("Should throw ExcelProcessingException for general errors")
        void bulkUploadFile_ExcelProcessingError() {
            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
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

            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any(), any());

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
            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(emptyList);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any(), any());

            ResponseEntity<ResponseBodyWrapperDto<LoanUploadResponse>> response =
                    bulkLoanController.bulkUploadFile(mockFile, LoanTypesEnum.INDIVIDUAL);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            LoanUploadResponse data = response.getBody().getData();
            assertNull(data.getBatchId());
            assertEquals(0, data.getTotalCount());
            assertEquals(0, data.getSuccessCount());
            assertEquals(0, data.getFailedCount());
            assertTrue(data.getFailedRecords().isEmpty());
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
                    .reviewedBy("Test User")
                    .reviewedById(UUID.randomUUID())
                    .reviewedDate(new Timestamp(System.currentTimeMillis()))
                    .build();

            when(bulkLoanService.processBulkLoanApproval("batch-123", "APPROVE", null))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> response =
                    bulkLoanController.bulkLoanApprove(request);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            BulkLoanApprovalResponse data = response.getBody().getData();
            assertEquals("batch-123", data.getBatchId());
            assertEquals(5, data.getTotalCount());
            assertEquals(5, data.getApprovedCount());
            assertEquals(0, data.getFailedCount());

            verify(bulkLoanService).processBulkLoanApproval("batch-123", "APPROVE", null);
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
                    .reviewedBy("Test User")
                    .reviewedById(UUID.randomUUID())
                    .reviewedDate(new Timestamp(System.currentTimeMillis()))
                    .build();

            when(bulkLoanService.processBulkLoanApproval("batch-456", "REJECT", null))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> response =
                    bulkLoanController.bulkLoanApprove(request);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            BulkLoanApprovalResponse data = response.getBody().getData();
            assertEquals(0, data.getApprovedCount());
            assertEquals(3, data.getFailedCount());

            verify(bulkLoanService).processBulkLoanApproval("batch-456", "REJECT", null);
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void bulkApprove_BatchNotFound() {
            BulkLoanApprovalRequest request = new BulkLoanApprovalRequest();
            request.setBatchId("invalid-batch");
            request.setStatus("APPROVE");

            when(bulkLoanService.processBulkLoanApproval("invalid-batch", "APPROVE", null))
                    .thenThrow(new BadRequestException("Batch not found with ID: invalid-batch"));

            assertThrows(BadRequestException.class, () -> bulkLoanController.bulkLoanApprove(request));

            verify(bulkLoanService).processBulkLoanApproval("invalid-batch", "APPROVE", null);
        }

        @Test
        @DisplayName("Should handle unexpected errors")
        void bulkApprove_UnexpectedError() {
            BulkLoanApprovalRequest request = new BulkLoanApprovalRequest();
            request.setBatchId("batch-789");
            request.setStatus("APPROVE");

            when(bulkLoanService.processBulkLoanApproval("batch-789", "APPROVE", null))
                    .thenThrow(new RuntimeException("Database connection failed"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.bulkLoanApprove(request));

            assertTrue(thrown.getMessage().contains("Error processing bulk approval"));
        }
    }

    @Nested
    @DisplayName("Bulk Review Endpoint Tests")
    class BulkReviewTests {

        @Test
        @DisplayName("Should successfully initiate bulk loan review")
        void bulkReview_Success() {
            BulkLoanReviewRequest request = BulkLoanReviewRequest.builder()
                    .batchId("batch-123")
                    .comment("All documents verified")
                    .build();

            BulkLoanApprovalResponse mockResponse = BulkLoanApprovalResponse.builder()
                    .batchId("batch-123")
                    .totalCount(5)
                    .approvedCount(0)
                    .failedCount(0)
                    .message("Review initiated for 5 bulk loan requests. Processing in background.")
                    .build();

            when(bulkLoanService.processBulkLoanReview("batch-123", "All documents verified"))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> response =
                    bulkLoanController.bulkLoanReview(request);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            BulkLoanApprovalResponse data = response.getBody().getData();
            assertEquals("batch-123", data.getBatchId());
            assertEquals(5, data.getTotalCount());
            assertTrue(data.getMessage().contains("Review initiated"));

            verify(bulkLoanService).processBulkLoanReview("batch-123", "All documents verified");
        }

        @Test
        @DisplayName("Should successfully review without comment")
        void bulkReview_WithoutComment() {
            BulkLoanReviewRequest request = BulkLoanReviewRequest.builder()
                    .batchId("batch-456")
                    .build();

            BulkLoanApprovalResponse mockResponse = BulkLoanApprovalResponse.builder()
                    .batchId("batch-456")
                    .totalCount(3)
                    .approvedCount(0)
                    .failedCount(0)
                    .message("Review initiated for 3 bulk loan requests. Processing in background.")
                    .build();

            when(bulkLoanService.processBulkLoanReview("batch-456", null))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> response =
                    bulkLoanController.bulkLoanReview(request);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("batch-456", response.getBody().getData().getBatchId());

            verify(bulkLoanService).processBulkLoanReview("batch-456", null);
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void bulkReview_BatchNotFound() {
            BulkLoanReviewRequest request = BulkLoanReviewRequest.builder()
                    .batchId("invalid-batch")
                    .build();

            when(bulkLoanService.processBulkLoanReview("invalid-batch", null))
                    .thenThrow(new BadRequestException("Batch not found or not in VALIDATED status. Batch ID: invalid-batch"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.bulkLoanReview(request));

            assertTrue(thrown.getMessage().contains("Batch not found"));
            verify(bulkLoanService).processBulkLoanReview("invalid-batch", null);
        }

        @Test
        @DisplayName("Should throw BadRequestException when no validated loans found")
        void bulkReview_NoValidatedLoans() {
            BulkLoanReviewRequest request = BulkLoanReviewRequest.builder()
                    .batchId("batch-no-validated")
                    .build();

            when(bulkLoanService.processBulkLoanReview("batch-no-validated", null))
                    .thenThrow(new BadRequestException("No validated bulk loan requests found for this batch. Batch ID: batch-no-validated"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.bulkLoanReview(request));

            assertTrue(thrown.getMessage().contains("No validated bulk loan requests found"));
        }

        @Test
        @DisplayName("Should handle unexpected errors")
        void bulkReview_UnexpectedError() {
            BulkLoanReviewRequest request = BulkLoanReviewRequest.builder()
                    .batchId("batch-error")
                    .build();

            when(bulkLoanService.processBulkLoanReview("batch-error", null))
                    .thenThrow(new RuntimeException("Database connection failed"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.bulkLoanReview(request));

            assertTrue(thrown.getMessage().contains("Error processing bulk review"));
        }

        @Test
        @DisplayName("Should return correct response status")
        void bulkReview_CorrectResponseStatus() {
            BulkLoanReviewRequest request = BulkLoanReviewRequest.builder()
                    .batchId("batch-status-test")
                    .build();

            BulkLoanApprovalResponse mockResponse = BulkLoanApprovalResponse.builder()
                    .batchId("batch-status-test")
                    .totalCount(1)
                    .approvedCount(0)
                    .failedCount(0)
                    .message("Review initiated")
                    .build();

            when(bulkLoanService.processBulkLoanReview("batch-status-test", null))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanApprovalResponse>> response =
                    bulkLoanController.bulkLoanReview(request);

            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }
    }

    @Nested
    @DisplayName("Response Status Tests")
    class ResponseStatusTests {

        @Test
        @DisplayName("Should return correct response status in bulk upload response")
        void responseStatus_InBulkUploadResponse() {
            List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequestModels(1);
            when(bulkLoanService.processBulkUploadFileToBulkRequest(any(MultipartFile.class), any()))
                    .thenReturn(bulkLoanRequests);
            doNothing().when(bulkLoanProcessorAsync).processBulkLoanRequestsAsync(any(), any());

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
            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .build();

            when(bulkLoanService.searchBulkLoanRequests(any(), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(BulkLoanSearchCriteria.builder().build(), PageRequest.of(0, 20));

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            verify(bulkLoanService).searchBulkLoanRequests(any(), any(Pageable.class));
        }

        @Test
        @DisplayName("Should throw BadRequestException on service error")
        void listBulkLoanRequests_ServiceError() {
            when(bulkLoanService.searchBulkLoanRequests(any(), any(Pageable.class)))
                    .thenThrow(new RuntimeException("Database error"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.listBulkLoanRequests(BulkLoanSearchCriteria.builder().build(), PageRequest.of(0, 20)));

            assertTrue(thrown.getMessage().contains("Error retrieving bulk loan summaries"));
        }

        @Test
        @DisplayName("Should successfully list bulk loan requests filtered by status")
        void listBulkLoanRequests_WithStatusFilter() {
            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .build();

            List<String> statuses = List.of("PENDING_APPROVAL", "VALIDATED");

            when(bulkLoanService.searchBulkLoanRequests(any(), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(BulkLoanSearchCriteria.builder().statuses(statuses).build(), PageRequest.of(0, 20));

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            verify(bulkLoanService).searchBulkLoanRequests(any(), any(Pageable.class));
        }

        @Test
        @DisplayName("Should successfully list bulk loan requests with single status filter")
        void listBulkLoanRequests_WithSingleStatusFilter() {
            BulkLoanPageResponse mockResponse = BulkLoanPageResponse.builder()
                    .build();

            List<String> statuses = List.of("APPROVED");

            when(bulkLoanService.searchBulkLoanRequests(any(), any(Pageable.class)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanPageResponse>> response =
                    bulkLoanController.listBulkLoanRequests(BulkLoanSearchCriteria.builder().statuses(statuses).build(), PageRequest.of(0, 20));

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());

            verify(bulkLoanService).searchBulkLoanRequests(any(), any(Pageable.class));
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

            when(bulkLoanService.getBulkLoanRequestById(requestId))
                    .thenReturn(mockRequest);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanRequestModel>> response =
                    bulkLoanController.getBulkLoanRequestById(requestId);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());
            assertEquals(requestId, response.getBody().getData().getRequestId());

            verify(bulkLoanService).getBulkLoanRequestById(requestId);
        }

        @Test
        @DisplayName("Should throw BadRequestException when request not found")
        void getBulkLoanRequestById_NotFound() {
            UUID requestId = UUID.randomUUID();

            when(bulkLoanService.getBulkLoanRequestById(requestId))
                    .thenThrow(new BadRequestException("Bulk loan request not found with ID: " + requestId));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBulkLoanRequestById(requestId));

            assertTrue(thrown.getMessage().contains("Bulk loan request not found"));
            verify(bulkLoanService).getBulkLoanRequestById(requestId);
        }

        @Test
        @DisplayName("Should handle unexpected service errors")
        void getBulkLoanRequestById_UnexpectedError() {
            UUID requestId = UUID.randomUUID();

            when(bulkLoanService.getBulkLoanRequestById(requestId))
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

            when(bulkLoanService.getBulkLoanRequestById(requestId))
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

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().build());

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

            verify(bulkLoanService).getBatchByBatchId(any(), eq(false));
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void getBatchByBatchId_NotFound() {
            String batchId = "invalid-batch-id";

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenThrow(new BadRequestException("Batch not found with ID: " + batchId));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().build()));

            assertTrue(thrown.getMessage().contains("Batch not found"));
            verify(bulkLoanService).getBatchByBatchId(any(), eq(false));
        }

        @Test
        @DisplayName("Should handle unexpected service errors")
        void getBatchByBatchId_UnexpectedError() {
            String batchId = "batch-789";

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenThrow(new RuntimeException("Database error"));

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().build()));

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

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().build());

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

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().build());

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

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().build());

            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
        }

        @Test
        @DisplayName("Should include deleted items when includeDeleted is true")
        void getBatchByBatchId_IncludeDeleted() {
            String batchId = "batch-with-deleted";

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(5)
                    .successfulCount(3)
                    .failedCount(2)
                    .status("VALIDATED")
                    .build();

            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(5);

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(items)
                    .build();

            when(bulkLoanService.getBatchByBatchId(any(), eq(true)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, true, BulkLoanSearchCriteria.builder().build());

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(5, response.getBody().getData().getItems().size());

            verify(bulkLoanService).getBatchByBatchId(any(), eq(true));
        }

        @Test
        @DisplayName("Should apply status filter when provided")
        void getBatchByBatchId_WithStatusFilter() {
            String batchId = "batch-with-filter";
            List<String> statuses = List.of("APPROVED", "PENDING_APPROVAL");

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(3)
                    .successfulCount(3)
                    .status("VALIDATED")
                    .build();

            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(3);

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(items)
                    .build();

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().statuses(statuses).build());

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(3, response.getBody().getData().getItems().size());
            verify(bulkLoanService).getBatchByBatchId(any(), eq(false));
        }

        @Test
        @DisplayName("Should apply customerId filter when provided")
        void getBatchByBatchId_WithCustomerIdFilter() {
            String batchId = "batch-customer-filter";
            String customerId = "CUST123";

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(2)
                    .build();

            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(2);

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(items)
                    .build();

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder().customerId(customerId).build());

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(2, response.getBody().getData().getItems().size());
            verify(bulkLoanService).getBatchByBatchId(any(), eq(false));
        }

        @Test
        @DisplayName("Should apply multiple filters when provided")
        void getBatchByBatchId_WithMultipleFilters() {
            String batchId = "batch-multi-filter";
            List<String> statuses = List.of("APPROVED");
            String customerId = "CUST123";
            String productName = "Personal Loan";

            BulkLoanBatchResponse.BatchSummary summary = BulkLoanBatchResponse.BatchSummary.builder()
                    .batchId(batchId)
                    .totalCount(1)
                    .build();

            List<BulkLoanRequestModel> items = createMockBulkLoanRequestModels(1);

            BulkLoanBatchResponse mockResponse = BulkLoanBatchResponse.builder()
                    .summary(summary)
                    .items(items)
                    .build();

            when(bulkLoanService.getBatchByBatchId(any(), eq(false)))
                    .thenReturn(mockResponse);

            ResponseEntity<ResponseBodyWrapperDto<BulkLoanBatchResponse>> response =
                    bulkLoanController.getBatchByBatchId(batchId, false, BulkLoanSearchCriteria.builder()
                            .statuses(statuses)
                            .customerId(customerId)
                            .productName(productName)
                            .build());

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(1, response.getBody().getData().getItems().size());
            verify(bulkLoanService).getBatchByBatchId(any(), eq(false));
        }
    }

    @Nested
    @DisplayName("Get Bulk Upload Stats Endpoint Tests")
    class GetBulkUploadStatsTests {

        @Test
        @DisplayName("Should successfully retrieve bulk upload statistics")
        void getBulkUploadStats_Success() {
            BulkUploadStatsResponse mockStats = BulkUploadStatsResponse.builder()
                    .totalBatches(100L)
                    .approvedBatches(60L)
                    .pendingApprovalBatches(20L)
                    .rejectedBatches(10L)
                    .failedBatches(5L)
                    .validatedBatches(3L)
                    .validatingBatches(2L)
                    .build();

            when(bulkLoanService.getBulkUploadStats(null, false)).thenReturn(mockStats);

            ResponseEntity<ResponseBodyWrapperDto<BulkUploadStatsResponse>> response =
                    bulkLoanController.getBulkUploadStats(null, false);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());

            BulkUploadStatsResponse data = response.getBody().getData();
            assertEquals(100L, data.getTotalBatches());
            assertEquals(60L, data.getApprovedBatches());
            assertEquals(20L, data.getPendingApprovalBatches());
            assertEquals(10L, data.getRejectedBatches());
            assertEquals(5L, data.getFailedBatches());
            assertEquals(3L, data.getValidatedBatches());
            assertEquals(2L, data.getValidatingBatches());

            verify(bulkLoanService).getBulkUploadStats(null, false);
        }

        @Test
        @DisplayName("Should return zero counts when no batches exist")
        void getBulkUploadStats_NoBatches() {
            BulkUploadStatsResponse mockStats = BulkUploadStatsResponse.builder()
                    .totalBatches(0L)
                    .approvedBatches(0L)
                    .pendingApprovalBatches(0L)
                    .rejectedBatches(0L)
                    .failedBatches(0L)
                    .validatedBatches(0L)
                    .validatingBatches(0L)
                    .build();

            when(bulkLoanService.getBulkUploadStats(null, false)).thenReturn(mockStats);

            ResponseEntity<ResponseBodyWrapperDto<BulkUploadStatsResponse>> response =
                    bulkLoanController.getBulkUploadStats(null, false);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            BulkUploadStatsResponse data = response.getBody().getData();
            assertEquals(0L, data.getTotalBatches());
            assertEquals(0L, data.getApprovedBatches());
            assertEquals(0L, data.getPendingApprovalBatches());
        }

        @Test
        @DisplayName("Should handle service exceptions")
        void getBulkUploadStats_ServiceException() {
            when(bulkLoanService.getBulkUploadStats(null, false))
                    .thenThrow(new RuntimeException("Database connection error"));

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanController.getBulkUploadStats(null, false));

            assertTrue(exception.getMessage().contains("Error retrieving bulk loan statistics"));

            verify(bulkLoanService).getBulkUploadStats(null, false);
        }

        @Test
        @DisplayName("Should return correct response structure")
        void getBulkUploadStats_ResponseStructure() {
            BulkUploadStatsResponse mockStats = BulkUploadStatsResponse.builder()
                    .totalBatches(50L)
                    .approvedBatches(30L)
                    .pendingApprovalBatches(15L)
                    .rejectedBatches(5L)
                    .failedBatches(0L)
                    .validatedBatches(0L)
                    .validatingBatches(0L)
                    .build();

            when(bulkLoanService.getBulkUploadStats(null, false)).thenReturn(mockStats);

            ResponseEntity<ResponseBodyWrapperDto<BulkUploadStatsResponse>> response =
                    bulkLoanController.getBulkUploadStats(null, false);

            assertNotNull(response.getBody().getStatus());
            assertEquals("0", response.getBody().getStatus().getStatusCode());
            assertEquals("Success", response.getBody().getStatus().getStatusDesc());
            assertNotNull(response.getBody().getData());
        }
    }

    private List<BulkLoanRequestModel> createMockBulkLoanRequestModels(int count) {
        List<BulkLoanRequestModel> models = new ArrayList<>();
        String batchId = "batch-" + UUID.randomUUID().toString().substring(0, 8);
        for (int i = 0; i < count; i++) {
            BulkLoanRequestModel model = createMockBulkLoanRequestModel("PENDING");
            model.setBatchId(batchId);
            models.add(model);
        }
        return models;
    }

    private BulkLoanRequestModel createMockBulkLoanRequestModel(String statusString) {
        BulkLoanRequestModel model = new BulkLoanRequestModel();
        model.setRequestId(UUID.randomUUID());
        model.setAcctNo("ACC" + UUID.randomUUID().toString().substring(0, 8));
        model.setStatus(LoanStatus.valueOf(statusString));
        model.setPrincipal(BigDecimal.valueOf(10000.0));
        model.setInterestRate(BigDecimal.valueOf(5.5));
        model.setTenorValue(12);
        model.setCustomerId("customer-" + UUID.randomUUID().toString().substring(0, 8));
        model.setBatchId("batch-" + UUID.randomUUID().toString().substring(0, 8));
        return model;
    }

    private UserProfileDto createMockUserProfile() {
        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");
        userProfile.setBranch("Main Branch");
        return userProfile;
    }
}

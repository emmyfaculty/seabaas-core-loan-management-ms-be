package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.BulkUploadProperties;
import co.peerless.seabaas.dto.request.BulkLoanSearchCriteria;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.BulkLoanBatchResponse;
import co.peerless.seabaas.dto.response.BulkLoanPageResponse;
import co.peerless.seabaas.dto.response.BulkUploadStatsResponse;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.repository.lms.BulkLoanRequestRepository;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanUploadRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BulkLoanServiceTest {

    @Mock
    private LoanUploadRepository loanUploadRepository;

    @Mock
    private BulkUploadProperties bulkUploadProperties;

    @Mock
    private BulkLoanSummaryRepository bulkLoanSummaryRepository;

    @Mock
    private DocumentUploadClient documentUploadClient;

    @Mock
    private BulkLoanProcessorAsync bulkLoanProcessorAsync;

    @Mock
    private SystemUserAuthenticationService systemUserAuthenticationService;

    @Mock
    private RetrieveUserDetailsService retrieveUserDetailsService;

    @Mock
    private BulkLoanRequestRepository bulkLoanRequestRepository;

    @Mock
    private CamsService camsService;

    @Mock
    private LoggerUtil log;

    @InjectMocks
    private BulkLoanService bulkLoanService;

    private UserProfileDto mockUserProfile;
    private String testBatchId;

    @BeforeEach
    void setUp() {
        testBatchId = UUID.randomUUID().toString();

        // Inject the mock LoggerUtil via reflection since it's field-injected with @Autowired
        ReflectionTestUtils.setField(bulkLoanService, "log", log);

        mockUserProfile = new UserProfileDto();
        mockUserProfile.setId(UUID.randomUUID());
        mockUserProfile.setFirstname("Test");
        mockUserProfile.setLastname("User");
        mockUserProfile.setBranch("Main Branch");
        mockUserProfile.setTenant_id(UUID.randomUUID().toString());
        mockUserProfile.setIs_superuser(false);
    }

    @Nested
    @DisplayName("Process Bulk Loan Review Tests")
    class ProcessBulkLoanReviewTests {

        @Test
        @DisplayName("Should successfully initiate bulk loan review")
        void processBulkLoanReview_Success() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
                when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                        .thenReturn(5L);
                doNothing().when(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                        anyString(), anyString(), anyString(), anyString(), any(UUID.class), anyBoolean());

                BulkLoanApprovalResponse response = bulkLoanService.processBulkLoanReview(testBatchId, "Test comment");

                assertNotNull(response);
                assertEquals(testBatchId, response.getBatchId());
                assertEquals(5, response.getTotalCount());
                assertEquals(0, response.getApprovedCount());
                assertEquals(0, response.getFailedCount());
                assertTrue(response.getMessage().contains("Review initiated"));

                verify(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                        eq(testBatchId), eq("Test comment"), anyString(), anyString(), any(UUID.class), eq(false));
            }
        }

        @Test
        @DisplayName("Should successfully initiate bulk loan review for super user")
        void processBulkLoanReview_SuperUser() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                mockUserProfile.setIs_superuser(true);
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
                when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                        .thenReturn(3L);
                doNothing().when(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                        anyString(), any(), anyString(), anyString(), any(UUID.class), anyBoolean());

                BulkLoanApprovalResponse response = bulkLoanService.processBulkLoanReview(testBatchId, null);

                assertNotNull(response);
                assertEquals(3, response.getTotalCount());

                verify(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                        eq(testBatchId), isNull(), anyString(), anyString(), any(UUID.class), eq(true));
            }
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void processBulkLoanReview_BatchNotFound() {
            when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                    .thenReturn(Optional.empty());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanService.processBulkLoanReview(testBatchId, null));

            assertTrue(exception.getMessage().contains("Batch not found or not in VALIDATED status"));
            verify(bulkLoanProcessorAsync, never()).processBulkLoanReviewAsync(
                    anyString(), any(), anyString(), anyString(), any(UUID.class), anyBoolean());
        }

        @Test
        @DisplayName("Should throw BadRequestException when no validated loans found")
        void processBulkLoanReview_NoValidatedLoans() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(0L);

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanService.processBulkLoanReview(testBatchId, null));

            assertTrue(exception.getMessage().contains("No validated bulk loan requests found"));
        }

        @Test
        @DisplayName("Should throw BadRequestException when async processing fails")
        void processBulkLoanReview_AsyncProcessingFails() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
                when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                        .thenReturn(5L);
                doThrow(new RuntimeException("Async processing error"))
                        .when(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                                anyString(), anyString(), anyString(), anyString(), any(UUID.class), anyBoolean());

                BadRequestException exception = assertThrows(BadRequestException.class,
                        () -> bulkLoanService.processBulkLoanReview(testBatchId, "comment"));

                assertTrue(exception.getMessage().contains("Failed to initiate review processing"));
            }
        }
    }

    @Nested
    @DisplayName("Process Bulk Loan Approval Tests")
    class ProcessBulkLoanApprovalTests {

        @Test
        @DisplayName("Should successfully approve bulk loans")
        void processBulkLoanApproval_ApproveSuccess() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(3, LoanStatus.PENDING_APPROVAL);

                when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                        .thenReturn(bulkLoanRequests);
                when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("test-token");
                when(retrieveUserDetailsService.decodeTokenToUserDetails(any(DecodeDto.class), anyString()))
                        .thenReturn(mockUserProfile);

                EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
                businessData.setDate(LocalDate.now().toString());
                when(camsService.eocDate()).thenReturn(businessData);

                doNothing().when(bulkLoanProcessorAsync).processBulkLoanApproval(
                        any(BulkLoanRequestModel.class), any(UserProfileDto.class), anyString(), any(LocalDate.class));
                when(bulkLoanSummaryRepository.save(any(BulkLoanSummaryModel.class))).thenReturn(summary);

                BulkLoanApprovalResponse response = bulkLoanService.processBulkLoanApproval(testBatchId, "APPROVE", "Approved");

                assertNotNull(response);
                assertEquals(testBatchId, response.getBatchId());
                assertEquals(3, response.getTotalCount());
                assertEquals(3, response.getApprovedCount());
                assertEquals(0, response.getFailedCount());
                assertNotNull(response.getReviewedBy());
                assertNotNull(response.getReviewedById());
                assertNotNull(response.getReviewedDate());
                assertEquals("Test User", response.getReviewedBy());

                verify(bulkLoanProcessorAsync, times(3)).processBulkLoanApproval(
                        any(BulkLoanRequestModel.class), any(UserProfileDto.class), eq("Approved"), any(LocalDate.class));
            }
        }

        @Test
        @DisplayName("Should successfully reject bulk loans")
        void processBulkLoanApproval_RejectSuccess() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(2, LoanStatus.PENDING_APPROVAL);

                when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                        .thenReturn(bulkLoanRequests);
                when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("test-token");
                when(retrieveUserDetailsService.decodeTokenToUserDetails(any(DecodeDto.class), anyString()))
                        .thenReturn(mockUserProfile);

                EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
                businessData.setDate(LocalDate.now().toString());
                when(camsService.eocDate()).thenReturn(businessData);

                when(bulkLoanRequestRepository.save(any(BulkLoanRequestModel.class))).thenAnswer(i -> i.getArgument(0));
                when(bulkLoanSummaryRepository.save(any(BulkLoanSummaryModel.class))).thenReturn(summary);

                BulkLoanApprovalResponse response = bulkLoanService.processBulkLoanApproval(testBatchId, "REJECT", "Rejected due to policy");

                assertNotNull(response);
                assertEquals(testBatchId, response.getBatchId());
                assertEquals(2, response.getTotalCount());
                assertEquals(0, response.getApprovedCount());
                assertEquals(2, response.getFailedCount());
                assertNotNull(response.getReviewedBy());
                assertNotNull(response.getReviewedById());
                assertNotNull(response.getReviewedDate());

                verify(bulkLoanRequestRepository, times(2)).save(any(BulkLoanRequestModel.class));
                verify(bulkLoanProcessorAsync, never()).processBulkLoanApproval(
                        any(BulkLoanRequestModel.class), any(UserProfileDto.class), anyString(), any(LocalDate.class));
            }
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not in PENDING_APPROVAL status")
        void processBulkLoanApproval_BatchNotPendingApproval() {
            when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                    .thenReturn(Optional.empty());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanService.processBulkLoanApproval(testBatchId, "APPROVE", null));

            assertTrue(exception.getMessage().contains("Batch not found or not in PENDING_APPROVAL status"));
        }

        @Test
        @DisplayName("Should return empty response when no pending loans found")
        void processBulkLoanApproval_NoPendingLoans() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());

            when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                    .thenReturn(new ArrayList<>());

            BulkLoanApprovalResponse response = bulkLoanService.processBulkLoanApproval(testBatchId, "APPROVE", null);

            assertNotNull(response);
            assertEquals(0, response.getTotalCount());
            assertTrue(response.getMessage().contains("No pending bulk loan requests found"));
        }

        @Test
        @DisplayName("Should throw BadRequestException for invalid status")
        void processBulkLoanApproval_InvalidStatus() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(1, LoanStatus.PENDING_APPROVAL);

                when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                        .thenReturn(bulkLoanRequests);
                when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("test-token");
                when(retrieveUserDetailsService.decodeTokenToUserDetails(any(DecodeDto.class), anyString()))
                        .thenReturn(mockUserProfile);

                EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
                businessData.setDate(LocalDate.now().toString());
                when(camsService.eocDate()).thenReturn(businessData);

                BadRequestException exception = assertThrows(BadRequestException.class,
                        () -> bulkLoanService.processBulkLoanApproval(testBatchId, "INVALID", null));

                assertTrue(exception.getMessage().contains("Invalid status"));
            }
        }

        @Test
        @DisplayName("Should throw BadRequestException when business date not available")
        void processBulkLoanApproval_NoBusinessDate() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(1, LoanStatus.PENDING_APPROVAL);

                when(bulkLoanSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                        .thenReturn(bulkLoanRequests);
                when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("test-token");
                when(retrieveUserDetailsService.decodeTokenToUserDetails(any(DecodeDto.class), anyString()))
                        .thenReturn(mockUserProfile);
                when(camsService.eocDate()).thenReturn(null);

                BadRequestException exception = assertThrows(BadRequestException.class,
                        () -> bulkLoanService.processBulkLoanApproval(testBatchId, "APPROVE", null));

                assertTrue(exception.getMessage().contains("Error retrieving business date"));
            }
        }
    }

    @Nested
    @DisplayName("Search Bulk Loan Requests Tests")
    class SearchBulkLoanRequestsTests {

        @Test
        @DisplayName("Should successfully search bulk upload summaries")
        void searchBulkLoanRequests_Success() {
            Pageable pageable = PageRequest.of(0, 10);
            List<BulkLoanSummaryModel> summaries = List.of(
                    createMockBulkUploadSummary("batch-1", BulkUploadStatus.VALIDATED.name()),
                    createMockBulkUploadSummary("batch-2", BulkUploadStatus.APPROVED.name())
            );
            Page<BulkLoanSummaryModel> page = new PageImpl<>(summaries, pageable, summaries.size());

            when(bulkLoanSummaryRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), eq(pageable))).thenReturn(page);

            BulkLoanPageResponse response = bulkLoanService.searchBulkLoanRequests(null, pageable);

            assertNotNull(response);
            assertNotNull(response.getItems());
            assertEquals(2, response.getItems().getTotalElements());

            verify(bulkLoanSummaryRepository).findAll(any(org.springframework.data.jpa.domain.Specification.class), eq(pageable));
        }

        @Test
        @DisplayName("Should return empty page when no summaries found")
        void searchBulkLoanRequests_EmptyResult() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<BulkLoanSummaryModel> emptyPage = new PageImpl<>(new ArrayList<>(), pageable, 0);

            when(bulkLoanSummaryRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), eq(pageable))).thenReturn(emptyPage);

            BulkLoanPageResponse response = bulkLoanService.searchBulkLoanRequests(null, pageable);

            assertNotNull(response);
            assertEquals(0, response.getItems().getTotalElements());
        }
    }

    @Nested
    @DisplayName("Get Bulk Loan Request By ID Tests")
    class GetBulkLoanRequestByIdTests {

        @Test
        @DisplayName("Should successfully get bulk loan request by ID")
        void getBulkLoanRequestById_Success() {
            UUID requestId = UUID.randomUUID();
            BulkLoanRequestModel mockRequest = createMockBulkLoanRequest(LoanStatus.PENDING);
            mockRequest.setRequestId(requestId);

            when(bulkLoanRequestRepository.findById(requestId)).thenReturn(Optional.of(mockRequest));

            BulkLoanRequestModel result = bulkLoanService.getBulkLoanRequestById(requestId);

            assertNotNull(result);
            assertEquals(requestId, result.getRequestId());

            verify(bulkLoanRequestRepository).findById(requestId);
        }

        @Test
        @DisplayName("Should throw BadRequestException when request not found")
        void getBulkLoanRequestById_NotFound() {
            UUID requestId = UUID.randomUUID();
            when(bulkLoanRequestRepository.findById(requestId)).thenReturn(Optional.empty());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanService.getBulkLoanRequestById(requestId));

            assertTrue(exception.getMessage().contains("Bulk loan request not found"));
        }
    }

    @Nested
    @DisplayName("Get Batch By Batch ID Tests")
    class GetBatchByBatchIdTests {

        @Test
        @DisplayName("Should successfully get batch by batch ID")
        void getBatchByBatchId_Success() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(5, LoanStatus.SUCCESSFUL);

            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findAll(any(Specification.class))).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanService.getBatchByBatchId(searchCriteria, false);

            assertNotNull(response);
            assertNotNull(response.getSummary());
            assertEquals(testBatchId, response.getSummary().getBatchId());
            assertEquals(5, response.getItems().size());

            verify(bulkLoanRequestRepository).findAll(any(Specification.class));
        }

        @Test
        @DisplayName("Should include deleted items when includeDeleted is true")
        void getBatchByBatchId_IncludeDeleted() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(3, LoanStatus.SUCCESSFUL);

            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findAll(any(Specification.class))).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanService.getBatchByBatchId(searchCriteria, true);

            assertNotNull(response);
            assertEquals(3, response.getItems().size());

            verify(bulkLoanRequestRepository).findAll(any(Specification.class));
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void getBatchByBatchId_NotFound() {
            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.empty());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanService.getBatchByBatchId(searchCriteria, false));

            assertTrue(exception.getMessage().contains("Batch not found"));
        }

        @Test
        @DisplayName("Should apply status filter when statuses are provided")
        void getBatchByBatchId_WithStatusesFilter() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(3, LoanStatus.APPROVED);

            List<String> statuses = List.of("APPROVED", "PENDING_APPROVAL");
            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .statuses(statuses)
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findAll(any(Specification.class))).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanService.getBatchByBatchId(searchCriteria, false);

            assertNotNull(response);
            assertEquals(3, response.getItems().size());
            verify(bulkLoanRequestRepository).findAll(any(Specification.class));
        }

        @Test
        @DisplayName("Should apply customerId filter when provided")
        void getBatchByBatchId_WithCustomerIdFilter() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(2, LoanStatus.SUCCESSFUL);

            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .customerId("CUST123")
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findAll(any(Specification.class))).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanService.getBatchByBatchId(searchCriteria, false);

            assertNotNull(response);
            assertEquals(2, response.getItems().size());
            verify(bulkLoanRequestRepository).findAll(any(Specification.class));
        }

        @Test
        @DisplayName("Should apply accountNumber filter when provided")
        void getBatchByBatchId_WithAccountNumberFilter() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(1, LoanStatus.SUCCESSFUL);

            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .accountNumber("1234567890")
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findAll(any(Specification.class))).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanService.getBatchByBatchId(searchCriteria, false);

            assertNotNull(response);
            assertEquals(1, response.getItems().size());
            verify(bulkLoanRequestRepository).findAll(any(Specification.class));
        }

        @Test
        @DisplayName("Should apply productName filter when provided")
        void getBatchByBatchId_WithProductNameFilter() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(4, LoanStatus.SUCCESSFUL);

            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .productName("Personal Loan")
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findAll(any(Specification.class))).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanService.getBatchByBatchId(searchCriteria, false);

            assertNotNull(response);
            assertEquals(4, response.getItems().size());
            verify(bulkLoanRequestRepository).findAll(any(Specification.class));
        }

        @Test
        @DisplayName("Should apply multiple filters when provided")
        void getBatchByBatchId_WithMultipleFilters() {
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(2, LoanStatus.APPROVED);

            BulkLoanSearchCriteria searchCriteria = BulkLoanSearchCriteria.builder()
                    .batchId(testBatchId)
                    .statuses(List.of("APPROVED"))
                    .customerId("CUST123")
                    .productName("Personal Loan")
                    .build();

            when(bulkLoanSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findAll(any(Specification.class))).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanService.getBatchByBatchId(searchCriteria, false);

            assertNotNull(response);
            assertEquals(2, response.getItems().size());
            verify(bulkLoanRequestRepository).findAll(any(Specification.class));
        }
    }

    @Nested
    @DisplayName("Delete Bulk Loan Requests Tests")
    class DeleteBulkLoanRequestsTests {

        @Test
        @DisplayName("Should successfully soft delete bulk loan requests")
        void deleteBulkLoanRequests_Success() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                List<UUID> requestIds = List.of(UUID.randomUUID(), UUID.randomUUID());
                List<BulkLoanRequestModel> requests = createMockBulkLoanRequests(2, LoanStatus.PENDING);
                requests.forEach(request -> request.setCreatedById(mockUserProfile.getId()));

                when(bulkLoanRequestRepository.findByRequestIdIn(requestIds)).thenReturn(requests);
                when(bulkLoanRequestRepository.saveAll(anyList())).thenReturn(requests);

                int deletedCount = bulkLoanService.deleteBulkLoanRequests(requestIds);

                assertEquals(2, deletedCount);
                verify(bulkLoanRequestRepository).saveAll(requests);
                assertTrue(requests.stream().allMatch(BulkLoanRequestModel::getIsDeleted));
            }
        }

        @Test
        @DisplayName("Should throw BadRequestException when no request IDs provided")
        void deleteBulkLoanRequests_NoIds() {
            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanService.deleteBulkLoanRequests(null));

            assertTrue(exception.getMessage().contains("No request IDs provided"));
        }

        @Test
        @DisplayName("Should throw BadRequestException when empty list provided")
        void deleteBulkLoanRequests_EmptyList() {
            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanService.deleteBulkLoanRequests(new ArrayList<>()));

            assertTrue(exception.getMessage().contains("No request IDs provided"));
        }

        @Test
        @DisplayName("Should throw BadRequestException when no requests found")
        void deleteBulkLoanRequests_NotFound() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                List<UUID> requestIds = List.of(UUID.randomUUID());
                when(bulkLoanRequestRepository.findByRequestIdIn(requestIds)).thenReturn(new ArrayList<>());

                BadRequestException exception = assertThrows(BadRequestException.class,
                        () -> bulkLoanService.deleteBulkLoanRequests(requestIds));

                assertTrue(exception.getMessage().contains("No bulk loan requests found"));
            }
        }
    }

    @Nested
    @DisplayName("Get Bulk Upload Stats Tests")
    class GetBulkUploadStatsTests {

        @Test
        @DisplayName("Should successfully retrieve bulk upload statistics")
        void getBulkUploadStats_Success() {
            // Mock repository count methods
            when(bulkLoanSummaryRepository.countByIsDeleted(false)).thenReturn(100L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.APPROVED.name(), false)).thenReturn(60L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.PENDING_APPROVAL.name(), false)).thenReturn(20L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.REJECTED.name(), false)).thenReturn(10L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.FAILED.name(), false)).thenReturn(5L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATED.name(), false)).thenReturn(3L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATING.name(), false)).thenReturn(2L);

            BulkUploadStatsResponse stats = bulkLoanService.getBulkUploadStats(null, false);

            assertNotNull(stats);
            assertEquals(100L, stats.getTotalBatches());
            assertEquals(60L, stats.getApprovedBatches());
            assertEquals(20L, stats.getPendingApprovalBatches());
            assertEquals(10L, stats.getRejectedBatches());
            assertEquals(5L, stats.getFailedBatches());
            assertEquals(3L, stats.getValidatedBatches());
            assertEquals(2L, stats.getValidatingBatches());

            verify(bulkLoanSummaryRepository).countByIsDeleted(false);
            verify(bulkLoanSummaryRepository).countByStatusAndIsDeleted(BulkUploadStatus.APPROVED.name(), false);
            verify(bulkLoanSummaryRepository).countByStatusAndIsDeleted(BulkUploadStatus.PENDING_APPROVAL.name(), false);
            verify(bulkLoanSummaryRepository).countByStatusAndIsDeleted(BulkUploadStatus.REJECTED.name(), false);
            verify(bulkLoanSummaryRepository).countByStatusAndIsDeleted(BulkUploadStatus.FAILED.name(), false);
            verify(bulkLoanSummaryRepository).countByStatusAndIsDeleted(BulkUploadStatus.VALIDATED.name(), false);
            verify(bulkLoanSummaryRepository).countByStatusAndIsDeleted(BulkUploadStatus.VALIDATING.name(), false);
        }

        @Test
        @DisplayName("Should return zero counts when no batches exist")
        void getBulkUploadStats_NoBatches() {
            when(bulkLoanSummaryRepository.countByIsDeleted(false)).thenReturn(0L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.APPROVED.name(), false)).thenReturn(0L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.PENDING_APPROVAL.name(), false)).thenReturn(0L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.REJECTED.name(), false)).thenReturn(0L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.FAILED.name(), false)).thenReturn(0L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATED.name(), false)).thenReturn(0L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATING.name(), false)).thenReturn(0L);

            BulkUploadStatsResponse stats = bulkLoanService.getBulkUploadStats(null, false);

            assertNotNull(stats);
            assertEquals(0L, stats.getTotalBatches());
            assertEquals(0L, stats.getApprovedBatches());
            assertEquals(0L, stats.getPendingApprovalBatches());
            assertEquals(0L, stats.getRejectedBatches());
            assertEquals(0L, stats.getFailedBatches());
            assertEquals(0L, stats.getValidatedBatches());
            assertEquals(0L, stats.getValidatingBatches());
        }

        @Test
        @DisplayName("Should handle mixed status counts")
        void getBulkUploadStats_MixedStatuses() {
            when(bulkLoanSummaryRepository.countByIsDeleted(false)).thenReturn(10L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.APPROVED.name(), false)).thenReturn(4L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.PENDING_APPROVAL.name(), false)).thenReturn(3L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.REJECTED.name(), false)).thenReturn(2L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.FAILED.name(), false)).thenReturn(1L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATED.name(), false)).thenReturn(0L);
            when(bulkLoanSummaryRepository.countByStatusAndIsDeleted(BulkUploadStatus.VALIDATING.name(), false)).thenReturn(0L);

            BulkUploadStatsResponse stats = bulkLoanService.getBulkUploadStats(null, false);

            assertNotNull(stats);
            assertEquals(10L, stats.getTotalBatches());
            assertEquals(4L, stats.getApprovedBatches());
            assertEquals(3L, stats.getPendingApprovalBatches());
            assertEquals(2L, stats.getRejectedBatches());
            assertEquals(1L, stats.getFailedBatches());
        }
    }

    @Nested
    @DisplayName("Process Approved Bulk Loans Tests")
    class ProcessApprovedBulkLoansTests {

        @Test
        @DisplayName("Should successfully process approved bulk loans with loan details")
        void processApprovedBulkLoans_Success() {
            // Arrange
            List<BulkLoanRequestModel> approvedLoans = new ArrayList<>();

            BulkLoanRequestModel loan1 = createMockBulkLoanRequest(LoanStatus.APPROVED);
            loan1.setLoanId(UUID.randomUUID());
            loan1.setLoanAccount("LOAN001");

            BulkLoanRequestModel loan2 = createMockBulkLoanRequest(LoanStatus.APPROVED);
            loan2.setLoanId(UUID.randomUUID());
            loan2.setLoanAccount("LOAN002");

            approvedLoans.add(loan1);
            approvedLoans.add(loan2);

            when(bulkLoanRequestRepository.findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED))
                    .thenReturn(approvedLoans);
            when(bulkLoanRequestRepository.save(any(BulkLoanRequestModel.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            int processedCount = bulkLoanService.processApprovedBulkLoans();

            // Assert
            assertEquals(2, processedCount);
            verify(bulkLoanRequestRepository).findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED);
            verify(bulkLoanRequestRepository, times(2)).save(any(BulkLoanRequestModel.class));

            // Verify status was updated to SUCCESSFUL
            assertEquals(LoanStatus.SUCCESSFUL, loan1.getStatus());
            assertEquals(LoanStatus.SUCCESSFUL, loan2.getStatus());
        }

        @Test
        @DisplayName("Should return zero when no approved loans found")
        void processApprovedBulkLoans_NoApprovedLoans() {
            // Arrange
            when(bulkLoanRequestRepository.findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED))
                    .thenReturn(new ArrayList<>());

            // Act
            int processedCount = bulkLoanService.processApprovedBulkLoans();

            // Assert
            assertEquals(0, processedCount);
            verify(bulkLoanRequestRepository).findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED);
            verify(bulkLoanRequestRepository, never()).save(any(BulkLoanRequestModel.class));
        }

        @Test
        @DisplayName("Should skip loans without loan details")
        void processApprovedBulkLoans_SkipLoansWithoutDetails() {
            // Arrange
            List<BulkLoanRequestModel> approvedLoans = new ArrayList<>();

            BulkLoanRequestModel loan1 = createMockBulkLoanRequest(LoanStatus.APPROVED);
            loan1.setLoanId(UUID.randomUUID());
            loan1.setLoanAccount("LOAN001");

            BulkLoanRequestModel loan2 = createMockBulkLoanRequest(LoanStatus.APPROVED);
            loan2.setLoanId(null); // Missing loan ID
            loan2.setLoanAccount(null); // Missing loan account

            approvedLoans.add(loan1);
            approvedLoans.add(loan2);

            when(bulkLoanRequestRepository.findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED))
                    .thenReturn(approvedLoans);
            when(bulkLoanRequestRepository.save(any(BulkLoanRequestModel.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            int processedCount = bulkLoanService.processApprovedBulkLoans();

            // Assert
            assertEquals(1, processedCount); // Only loan1 should be processed
            verify(bulkLoanRequestRepository).findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED);
            verify(bulkLoanRequestRepository, times(1)).save(any(BulkLoanRequestModel.class));

            // Verify only loan1 status was updated
            assertEquals(LoanStatus.SUCCESSFUL, loan1.getStatus());
            assertEquals(LoanStatus.APPROVED, loan2.getStatus()); // Should remain APPROVED
        }

        @Test
        @DisplayName("Should handle exceptions during processing")
        void processApprovedBulkLoans_ExceptionDuringProcessing() {
            // Arrange
            List<BulkLoanRequestModel> approvedLoans = new ArrayList<>();

            BulkLoanRequestModel loan1 = createMockBulkLoanRequest(LoanStatus.APPROVED);
            loan1.setLoanId(UUID.randomUUID());
            loan1.setLoanAccount("LOAN001");

            BulkLoanRequestModel loan2 = createMockBulkLoanRequest(LoanStatus.APPROVED);
            loan2.setLoanId(UUID.randomUUID());
            loan2.setLoanAccount("LOAN002");

            approvedLoans.add(loan1);
            approvedLoans.add(loan2);

            when(bulkLoanRequestRepository.findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED))
                    .thenReturn(approvedLoans);
            when(bulkLoanRequestRepository.save(any(BulkLoanRequestModel.class)))
                    .thenThrow(new RuntimeException("Database error"))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            int processedCount = bulkLoanService.processApprovedBulkLoans();

            // Assert
            assertEquals(1, processedCount); // Only second loan should succeed
            verify(bulkLoanRequestRepository).findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED);
            verify(bulkLoanRequestRepository, times(2)).save(any(BulkLoanRequestModel.class));
        }

        @Test
        @DisplayName("Should handle repository exception")
        void processApprovedBulkLoans_RepositoryException() {
            // Arrange
            when(bulkLoanRequestRepository.findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED))
                    .thenThrow(new RuntimeException("Database connection failed"));

            // Act & Assert
            assertThrows(RuntimeException.class, () -> bulkLoanService.processApprovedBulkLoans());
            verify(bulkLoanRequestRepository).findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED);
        }

        @Test
        @DisplayName("Should process large number of approved loans")
        void processApprovedBulkLoans_LargeVolume() {
            // Arrange
            List<BulkLoanRequestModel> approvedLoans = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                BulkLoanRequestModel loan = createMockBulkLoanRequest(LoanStatus.APPROVED);
                loan.setLoanId(UUID.randomUUID());
                loan.setLoanAccount("LOAN" + String.format("%03d", i));
                approvedLoans.add(loan);
            }

            when(bulkLoanRequestRepository.findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED))
                    .thenReturn(approvedLoans);
            when(bulkLoanRequestRepository.save(any(BulkLoanRequestModel.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            int processedCount = bulkLoanService.processApprovedBulkLoans();

            // Assert
            assertEquals(100, processedCount);
            verify(bulkLoanRequestRepository).findByStatusOrderByDateCreatedDesc(LoanStatus.APPROVED);
            verify(bulkLoanRequestRepository, times(100)).save(any(BulkLoanRequestModel.class));
        }
    }

    // Helper methods

    private BulkLoanSummaryModel createMockBulkUploadSummary(String batchId, String status) {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setId(UUID.randomUUID());
        summary.setBatchId(batchId);
        summary.setStatus(status);
        summary.setTotalCount(10);
        summary.setSuccessfulCount(8);
        summary.setFailedCount(2);
        summary.setTotalAmount(BigDecimal.valueOf(100000));
        summary.setLoanType(LoanTypesEnum.INDIVIDUAL.name());
        summary.setFileName("test_upload.csv");
        summary.setCreatedBy("Test User");
        summary.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
        return summary;
    }

    private BulkLoanSummaryModel createMockBulkUploadSummaryWithAmount(String batchId, String status, BigDecimal amount) {
        BulkLoanSummaryModel summary = createMockBulkUploadSummary(batchId, status);
        summary.setTotalAmount(amount);
        return summary;
    }

    private List<BulkLoanRequestModel> createMockBulkLoanRequests(int count, LoanStatus status) {
        List<BulkLoanRequestModel> requests = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            requests.add(createMockBulkLoanRequest(status));
        }
        return requests;
    }

    private BulkLoanRequestModel createMockBulkLoanRequest(LoanStatus status) {
        BulkLoanRequestModel request = new BulkLoanRequestModel();
        request.setRequestId(UUID.randomUUID());
        request.setBatchId(testBatchId);
        request.setStatus(status);
        request.setAcctNo("1234567890");
        request.setCustomerId("customer-123");
        request.setPrincipal(BigDecimal.valueOf(10000));
        request.setInterestRate(BigDecimal.valueOf(12.5));
        request.setTenorValue(12);
        request.setIsDeleted(false);
        request.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        return request;
    }
}

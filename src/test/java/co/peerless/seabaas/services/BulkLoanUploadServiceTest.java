package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.BulkUploadProperties;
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
import co.peerless.seabaas.model.lms.BulkUploadSummaryModel;
import co.peerless.seabaas.repository.lms.BulkLoanRequestRepository;
import co.peerless.seabaas.repository.lms.BulkUploadSummaryRepository;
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
class BulkLoanUploadServiceTest {

    @Mock
    private LoanUploadRepository loanUploadRepository;

    @Mock
    private BulkUploadProperties bulkUploadProperties;

    @Mock
    private BulkUploadSummaryRepository bulkUploadSummaryRepository;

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
    private BulkLoanUploadService bulkLoanUploadService;

    private UserProfileDto mockUserProfile;
    private String testBatchId;

    @BeforeEach
    void setUp() {
        testBatchId = UUID.randomUUID().toString();

        // Inject the mock LoggerUtil via reflection since it's field-injected with @Autowired
        ReflectionTestUtils.setField(bulkLoanUploadService, "log", log);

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

                BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
                when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                        .thenReturn(5L);
                doNothing().when(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                        anyString(), anyString(), anyString(), anyString(), any(UUID.class), anyBoolean());

                BulkLoanApprovalResponse response = bulkLoanUploadService.processBulkLoanReview(testBatchId, "Test comment");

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

                BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
                when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                        .thenReturn(3L);
                doNothing().when(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                        anyString(), any(), anyString(), anyString(), any(UUID.class), anyBoolean());

                BulkLoanApprovalResponse response = bulkLoanUploadService.processBulkLoanReview(testBatchId, null);

                assertNotNull(response);
                assertEquals(3, response.getTotalCount());

                verify(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                        eq(testBatchId), isNull(), anyString(), anyString(), any(UUID.class), eq(true));
            }
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void processBulkLoanReview_BatchNotFound() {
            when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                    .thenReturn(Optional.empty());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanUploadService.processBulkLoanReview(testBatchId, null));

            assertTrue(exception.getMessage().contains("Batch not found or not in VALIDATED status"));
            verify(bulkLoanProcessorAsync, never()).processBulkLoanReviewAsync(
                    anyString(), any(), anyString(), anyString(), any(UUID.class), anyBoolean());
        }

        @Test
        @DisplayName("Should throw BadRequestException when no validated loans found")
        void processBulkLoanReview_NoValidatedLoans() {
            BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(0L);

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanUploadService.processBulkLoanReview(testBatchId, null));

            assertTrue(exception.getMessage().contains("No validated bulk loan requests found"));
        }

        @Test
        @DisplayName("Should throw BadRequestException when async processing fails")
        void processBulkLoanReview_AsyncProcessingFails() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
                when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.VALIDATED.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                        .thenReturn(5L);
                doThrow(new RuntimeException("Async processing error"))
                        .when(bulkLoanProcessorAsync).processBulkLoanReviewAsync(
                                anyString(), anyString(), anyString(), anyString(), any(UUID.class), anyBoolean());

                BadRequestException exception = assertThrows(BadRequestException.class,
                        () -> bulkLoanUploadService.processBulkLoanReview(testBatchId, "comment"));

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

                BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(3, LoanStatus.PENDING_APPROVAL);

                when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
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
                when(bulkUploadSummaryRepository.save(any(BulkUploadSummaryModel.class))).thenReturn(summary);

                BulkLoanApprovalResponse response = bulkLoanUploadService.processBulkLoanApproval(testBatchId, "APPROVE", "Approved");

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

                BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(2, LoanStatus.PENDING_APPROVAL);

                when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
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
                when(bulkUploadSummaryRepository.save(any(BulkUploadSummaryModel.class))).thenReturn(summary);

                BulkLoanApprovalResponse response = bulkLoanUploadService.processBulkLoanApproval(testBatchId, "REJECT", "Rejected due to policy");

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
            when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                    .thenReturn(Optional.empty());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanUploadService.processBulkLoanApproval(testBatchId, "APPROVE", null));

            assertTrue(exception.getMessage().contains("Batch not found or not in PENDING_APPROVAL status"));
        }

        @Test
        @DisplayName("Should return empty response when no pending loans found")
        void processBulkLoanApproval_NoPendingLoans() {
            BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());

            when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                    .thenReturn(new ArrayList<>());

            BulkLoanApprovalResponse response = bulkLoanUploadService.processBulkLoanApproval(testBatchId, "APPROVE", null);

            assertNotNull(response);
            assertEquals(0, response.getTotalCount());
            assertTrue(response.getMessage().contains("No pending bulk loan requests found"));
        }

        @Test
        @DisplayName("Should throw BadRequestException for invalid status")
        void processBulkLoanApproval_InvalidStatus() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(1, LoanStatus.PENDING_APPROVAL);

                when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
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
                        () -> bulkLoanUploadService.processBulkLoanApproval(testBatchId, "INVALID", null));

                assertTrue(exception.getMessage().contains("Invalid status"));
            }
        }

        @Test
        @DisplayName("Should throw BadRequestException when business date not available")
        void processBulkLoanApproval_NoBusinessDate() {
            try (MockedStatic<CommonUtil> commonUtilMock = mockStatic(CommonUtil.class)) {
                commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(mockUserProfile);

                BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name());
                List<BulkLoanRequestModel> bulkLoanRequests = createMockBulkLoanRequests(1, LoanStatus.PENDING_APPROVAL);

                when(bulkUploadSummaryRepository.findByBatchIdAndStatus(testBatchId, BulkUploadStatus.PENDING_APPROVAL.name()))
                        .thenReturn(Optional.of(summary));
                when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                        .thenReturn(bulkLoanRequests);
                when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("test-token");
                when(retrieveUserDetailsService.decodeTokenToUserDetails(any(DecodeDto.class), anyString()))
                        .thenReturn(mockUserProfile);
                when(camsService.eocDate()).thenReturn(null);

                BadRequestException exception = assertThrows(BadRequestException.class,
                        () -> bulkLoanUploadService.processBulkLoanApproval(testBatchId, "APPROVE", null));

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
            List<BulkUploadSummaryModel> summaries = List.of(
                    createMockBulkUploadSummary("batch-1", BulkUploadStatus.VALIDATED.name()),
                    createMockBulkUploadSummary("batch-2", BulkUploadStatus.APPROVED.name())
            );
            Page<BulkUploadSummaryModel> page = new PageImpl<>(summaries, pageable, summaries.size());

            when(bulkUploadSummaryRepository.findAllByOrderByCreatedAtDesc(pageable)).thenReturn(page);

            BulkLoanPageResponse response = bulkLoanUploadService.searchBulkLoanRequests(null, pageable);

            assertNotNull(response);
            assertNotNull(response.getItems());
            assertEquals(2, response.getItems().getTotalElements());

            verify(bulkUploadSummaryRepository).findAllByOrderByCreatedAtDesc(pageable);
        }

        @Test
        @DisplayName("Should return empty page when no summaries found")
        void searchBulkLoanRequests_EmptyResult() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<BulkUploadSummaryModel> emptyPage = new PageImpl<>(new ArrayList<>(), pageable, 0);

            when(bulkUploadSummaryRepository.findAllByOrderByCreatedAtDesc(pageable)).thenReturn(emptyPage);

            BulkLoanPageResponse response = bulkLoanUploadService.searchBulkLoanRequests(null, pageable);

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

            BulkLoanRequestModel result = bulkLoanUploadService.getBulkLoanRequestById(requestId);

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
                    () -> bulkLoanUploadService.getBulkLoanRequestById(requestId));

            assertTrue(exception.getMessage().contains("Bulk loan request not found"));
        }
    }

    @Nested
    @DisplayName("Get Batch By Batch ID Tests")
    class GetBatchByBatchIdTests {

        @Test
        @DisplayName("Should successfully get batch by batch ID")
        void getBatchByBatchId_Success() {
            BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(5, LoanStatus.SUCCESSFUL);

            when(bulkUploadSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findByBatchIdAndIsDeleted(testBatchId, false)).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanUploadService.getBatchByBatchId(testBatchId, false);

            assertNotNull(response);
            assertNotNull(response.getSummary());
            assertEquals(testBatchId, response.getSummary().getBatchId());
            assertEquals(5, response.getItems().size());

            verify(bulkLoanRequestRepository).findByBatchIdAndIsDeleted(testBatchId, false);
            verify(bulkLoanRequestRepository, never()).findByBatchId(testBatchId);
        }

        @Test
        @DisplayName("Should include deleted items when includeDeleted is true")
        void getBatchByBatchId_IncludeDeleted() {
            BulkUploadSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            List<BulkLoanRequestModel> items = createMockBulkLoanRequests(3, LoanStatus.SUCCESSFUL);

            when(bulkUploadSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.findByBatchId(testBatchId)).thenReturn(items);

            BulkLoanBatchResponse response = bulkLoanUploadService.getBatchByBatchId(testBatchId, true);

            assertNotNull(response);
            assertEquals(3, response.getItems().size());

            verify(bulkLoanRequestRepository).findByBatchId(testBatchId);
            verify(bulkLoanRequestRepository, never()).findByBatchIdAndIsDeleted(anyString(), anyBoolean());
        }

        @Test
        @DisplayName("Should throw BadRequestException when batch not found")
        void getBatchByBatchId_NotFound() {
            when(bulkUploadSummaryRepository.findByBatchId(testBatchId)).thenReturn(Optional.empty());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanUploadService.getBatchByBatchId(testBatchId, false));

            assertTrue(exception.getMessage().contains("Batch not found"));
        }
    }

    @Nested
    @DisplayName("Delete Bulk Loan Requests Tests")
    class DeleteBulkLoanRequestsTests {

        @Test
        @DisplayName("Should successfully soft delete bulk loan requests")
        void deleteBulkLoanRequests_Success() {
            List<UUID> requestIds = List.of(UUID.randomUUID(), UUID.randomUUID());
            List<BulkLoanRequestModel> requests = createMockBulkLoanRequests(2, LoanStatus.PENDING);

            when(bulkLoanRequestRepository.findByRequestIdIn(requestIds)).thenReturn(requests);
            when(bulkLoanRequestRepository.saveAll(anyList())).thenReturn(requests);

            int deletedCount = bulkLoanUploadService.deleteBulkLoanRequests(requestIds);

            assertEquals(2, deletedCount);
            verify(bulkLoanRequestRepository).saveAll(requests);
            assertTrue(requests.stream().allMatch(BulkLoanRequestModel::getIsDeleted));
        }

        @Test
        @DisplayName("Should throw BadRequestException when no request IDs provided")
        void deleteBulkLoanRequests_NoIds() {
            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanUploadService.deleteBulkLoanRequests(null));

            assertTrue(exception.getMessage().contains("No request IDs provided"));
        }

        @Test
        @DisplayName("Should throw BadRequestException when empty list provided")
        void deleteBulkLoanRequests_EmptyList() {
            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanUploadService.deleteBulkLoanRequests(new ArrayList<>()));

            assertTrue(exception.getMessage().contains("No request IDs provided"));
        }

        @Test
        @DisplayName("Should throw BadRequestException when no requests found")
        void deleteBulkLoanRequests_NotFound() {
            List<UUID> requestIds = List.of(UUID.randomUUID());
            when(bulkLoanRequestRepository.findByRequestIdIn(requestIds)).thenReturn(new ArrayList<>());

            BadRequestException exception = assertThrows(BadRequestException.class,
                    () -> bulkLoanUploadService.deleteBulkLoanRequests(requestIds));

            assertTrue(exception.getMessage().contains("No bulk loan requests found"));
        }
    }

    @Nested
    @DisplayName("Get Bulk Upload Stats Tests")
    class GetBulkUploadStatsTests {

        @Test
        @DisplayName("Should successfully retrieve bulk upload statistics")
        void getBulkUploadStats_Success() {
            // Mock repository count methods
            when(bulkUploadSummaryRepository.count()).thenReturn(100L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.APPROVED.name())).thenReturn(60L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.PENDING_APPROVAL.name())).thenReturn(20L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.REJECTED.name())).thenReturn(10L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.FAILED.name())).thenReturn(5L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.VALIDATED.name())).thenReturn(3L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.VALIDATING.name())).thenReturn(2L);

            BulkUploadStatsResponse stats = bulkLoanUploadService.getBulkUploadStats();

            assertNotNull(stats);
            assertEquals(100L, stats.getTotalBatches());
            assertEquals(60L, stats.getApprovedBatches());
            assertEquals(20L, stats.getPendingApprovalBatches());
            assertEquals(10L, stats.getRejectedBatches());
            assertEquals(5L, stats.getFailedBatches());
            assertEquals(3L, stats.getValidatedBatches());
            assertEquals(2L, stats.getValidatingBatches());

            verify(bulkUploadSummaryRepository).count();
            verify(bulkUploadSummaryRepository).countByStatus(BulkUploadStatus.APPROVED.name());
            verify(bulkUploadSummaryRepository).countByStatus(BulkUploadStatus.PENDING_APPROVAL.name());
            verify(bulkUploadSummaryRepository).countByStatus(BulkUploadStatus.REJECTED.name());
            verify(bulkUploadSummaryRepository).countByStatus(BulkUploadStatus.FAILED.name());
            verify(bulkUploadSummaryRepository).countByStatus(BulkUploadStatus.VALIDATED.name());
            verify(bulkUploadSummaryRepository).countByStatus(BulkUploadStatus.VALIDATING.name());
        }

        @Test
        @DisplayName("Should return zero counts when no batches exist")
        void getBulkUploadStats_NoBatches() {
            when(bulkUploadSummaryRepository.count()).thenReturn(0L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.APPROVED.name())).thenReturn(0L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.PENDING_APPROVAL.name())).thenReturn(0L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.REJECTED.name())).thenReturn(0L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.FAILED.name())).thenReturn(0L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.VALIDATED.name())).thenReturn(0L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.VALIDATING.name())).thenReturn(0L);

            BulkUploadStatsResponse stats = bulkLoanUploadService.getBulkUploadStats();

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
            when(bulkUploadSummaryRepository.count()).thenReturn(10L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.APPROVED.name())).thenReturn(4L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.PENDING_APPROVAL.name())).thenReturn(3L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.REJECTED.name())).thenReturn(2L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.FAILED.name())).thenReturn(1L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.VALIDATED.name())).thenReturn(0L);
            when(bulkUploadSummaryRepository.countByStatus(BulkUploadStatus.VALIDATING.name())).thenReturn(0L);

            BulkUploadStatsResponse stats = bulkLoanUploadService.getBulkUploadStats();

            assertNotNull(stats);
            assertEquals(10L, stats.getTotalBatches());
            assertEquals(4L, stats.getApprovedBatches());
            assertEquals(3L, stats.getPendingApprovalBatches());
            assertEquals(2L, stats.getRejectedBatches());
            assertEquals(1L, stats.getFailedBatches());
        }
    }

    // Helper methods

    private BulkUploadSummaryModel createMockBulkUploadSummary(String batchId, String status) {
        BulkUploadSummaryModel summary = new BulkUploadSummaryModel();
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
        summary.setCreatedAt(Timestamp.valueOf(LocalDateTime.now()));
        summary.setUpdatedAt(Timestamp.valueOf(LocalDateTime.now()));
        return summary;
    }

    private BulkUploadSummaryModel createMockBulkUploadSummaryWithAmount(String batchId, String status, BigDecimal amount) {
        BulkUploadSummaryModel summary = createMockBulkUploadSummary(batchId, status);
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

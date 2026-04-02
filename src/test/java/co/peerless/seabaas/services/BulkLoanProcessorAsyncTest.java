package co.peerless.seabaas.services;

import co.peerless.seabaas.client.account.opening.AccountOpeningClient;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningResponseDto;
import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.customer.enquiries.CustomerEnquiriesProfileRetrieverService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.DecodeDto;
import co.peerless.seabaas.client.user.RetrieveUserDetailsService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.mapper.LoanUploadMapper;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.model.lms.BulkLoanRequestModel;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.repository.lms.BulkLoanRequestRepository;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.TokenContextHolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.http.ResponseEntity;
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
class BulkLoanProcessorAsyncTest {

    @Mock
    private RetrieveUserDetailsService retrieveUserDetailsService;

    @Mock
    private SystemUserAuthenticationService systemUserAuthenticationService;

    @Mock
    private CamsService camsService;

    @Mock
    private RetrieveProductCreditFactoryDetails retrieveProductDetails;

    @Mock
    private ChargeUtilityService chargeUtilityService;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private CommonUtil commonUtil;

    @Mock
    private ModelMapper modelMapper;

    @Mock
    private ChargeService chargeService;

    @Mock
    private BulkLoanRequestRepository bulkLoanRequestRepository;

    @Mock
    private BulkLoanSummaryRepository bulkLoanSummaryRepository;

    @Mock
    private CustomerEnquiriesProfileRetrieverService customerEnquiriesProfileRetrieverService;

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private LoanDisbursementService loanDisbursementService;

    @Mock
    private LoanUploadRepaymentScheduleService loanUploadRepaymentScheduleService;

    @Mock
    private LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;

    @Mock
    private AccountOpeningClient accountOpeningClient;

    @Mock
    private PropConfigs propConfigs;

    @Mock
    private LoanUploadMapper loanUploadMapper;

    @Mock
    private LoggerUtil log;

    @InjectMocks
    private BulkLoanProcessorAsync bulkLoanProcessorAsync;

    private String testBatchId;
    private UserProfileDto mockUserProfile;

    @BeforeEach
    void setUp() {
        testBatchId = UUID.randomUUID().toString();

        // Inject the mock LoggerUtil via reflection since it's field-injected with @Autowired
        ReflectionTestUtils.setField(bulkLoanProcessorAsync, "log", log);

        mockUserProfile = new UserProfileDto();
        mockUserProfile.setId(UUID.randomUUID());
        mockUserProfile.setFirstname("Test");
        mockUserProfile.setLastname("User");
        mockUserProfile.setBranch("Main Branch");
        mockUserProfile.setTenant_id(UUID.randomUUID().toString());
        mockUserProfile.setIs_superuser(false);
    }

    // Helper methods
    private BulkLoanRequestModel createMockBulkLoanRequest(String batchId, LoanStatus status) {
        BulkLoanRequestModel model = new BulkLoanRequestModel();
        model.setRequestId(UUID.randomUUID());
        model.setBatchId(batchId);
        model.setStatus(status);
        model.setCustomerId("CUST-001");
        model.setAcctNo("1234567890");
        model.setPrincipal(BigDecimal.valueOf(100000));
        model.setInterestRate(BigDecimal.valueOf(15));
        model.setTenorValue(12);
        model.setTenorPeriod(LoanTenorPeriod.MONTHS);
        model.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);
        model.setRepaymentPattern(String.valueOf(LoanRepaymentPattern.REDUCING_BALANCE));
        model.setProductId(UUID.randomUUID());
        model.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        return model;
    }

    private BulkLoanSummaryModel createMockBulkUploadSummary(String batchId, String status) {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setId(UUID.randomUUID());
        summary.setBatchId(batchId);
        summary.setStatus(status);
        summary.setTotalCount(5);
        summary.setSuccessfulCount(0);
        summary.setFailedCount(0);
        summary.setDateUpdated(Timestamp.valueOf(LocalDateTime.now()));
        return summary;
    }

    private LoanModel createMockLoanModel() {
        LoanModel loanModel = new LoanModel();
        loanModel.setLoanId(UUID.randomUUID());
        loanModel.setLoanAccount("LOAN-001");
        loanModel.setPrincipal(BigDecimal.valueOf(100000));
        loanModel.setInterestRate(BigDecimal.valueOf(15));
        loanModel.setTenorValue(12);
        loanModel.setTenorPeriod(LoanTenorPeriod.MONTHS);
        loanModel.setCurrency("NGN");
        loanModel.setStatus(LoanStatus.APPROVED);
        loanModel.setDisburseAcct("1234567890");
        loanModel.setTransactionSubSource(1);
        loanModel.setCreatedBy("Test User");
        loanModel.setReviewedBy("Reviewer");
        loanModel.setInitiatorBranch("Main Branch");
        loanModel.setReviewerBranch("Main Branch");
        loanModel.setProductName("Test Product");
        loanModel.setRelationshipOfficerCode("RO001");
        return loanModel;
    }

    private EocDateChangeResponse.Value createMockBusinessData(String date) {
        EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
        businessData.setDate(date);
        return businessData;
    }

    @Nested
    @DisplayName("Process Bulk Loan Review Async Tests")
    class ProcessBulkLoanReviewAsyncTests {

        @Test
        @DisplayName("Should successfully process bulk loan review")
        void processBulkLoanReviewAsync_Success() {
            List<BulkLoanRequestModel> bulkLoanRequests = List.of(
                    createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL),
                    createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL)
            );
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());

            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(bulkLoanRequests);
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.saveAll(anyList())).thenReturn(bulkLoanRequests);

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, "Test comment", mockUserProfile, false);

            verify(bulkLoanRequestRepository).findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL);
            verify(bulkLoanRequestRepository).saveAll(anyList());
            verify(bulkLoanSummaryRepository).findByBatchId(testBatchId);
            verify(bulkLoanSummaryRepository).save(any(BulkLoanSummaryModel.class));
        }

        @Test
        @DisplayName("Should update all loans to PENDING_APPROVAL status")
        void processBulkLoanReviewAsync_UpdatesStatusToPendingApproval() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();
            bulkLoanRequests.add(createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL));
            bulkLoanRequests.add(createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL));

            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());

            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(bulkLoanRequests);
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.saveAll(anyList())).thenAnswer(invocation -> {
                List<BulkLoanRequestModel> savedRequests = invocation.getArgument(0);
                // Verify all requests have PENDING_APPROVAL status
                savedRequests.forEach(req -> assertEquals(LoanStatus.PENDING_APPROVAL, req.getStatus()));
                return savedRequests;
            });

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, "Test comment", mockUserProfile, false);

            verify(bulkLoanRequestRepository).saveAll(anyList());
        }

        @Test
        @DisplayName("Should set reviewer information on all loans")
        void processBulkLoanReviewAsync_SetsReviewerInfo() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();
            bulkLoanRequests.add(createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL));

            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            String reviewer = "Test User";
            String reviewerBranch = "Main Branch";
            UUID reviewedById = UUID.randomUUID();

            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(bulkLoanRequests);
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.saveAll(anyList())).thenAnswer(invocation -> {
                List<BulkLoanRequestModel> savedRequests = invocation.getArgument(0);
                savedRequests.forEach(req -> {
                    assertEquals(reviewer, req.getReviewer());
                    assertEquals(reviewerBranch, req.getReviewerBranch());
                    assertEquals(mockUserProfile.getId(), req.getReviewedById());
                    assertNotNull(req.getReviewedDate());
                });
                return savedRequests;
            });

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, "Test comment", mockUserProfile, false);

            verify(bulkLoanRequestRepository).saveAll(anyList());
        }

        @Test
        @DisplayName("Should handle empty loan list gracefully")
        void processBulkLoanReviewAsync_EmptyLoanList() {
            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(new ArrayList<>());

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, "Test comment", mockUserProfile, false);

            verify(bulkLoanRequestRepository).findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL);
            verify(bulkLoanRequestRepository, never()).saveAll(anyList());
            verify(bulkLoanSummaryRepository, never()).findByBatchId(anyString());
        }

        @Test
        @DisplayName("Should update summary status to PENDING_APPROVAL")
        void processBulkLoanReviewAsync_UpdatesSummaryStatus() {
            List<BulkLoanRequestModel> bulkLoanRequests = List.of(
                    createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL)
            );
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());

            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(bulkLoanRequests);
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.saveAll(anyList())).thenReturn(bulkLoanRequests);

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, null, mockUserProfile, false);

            verify(bulkLoanSummaryRepository).save(argThat(savedSummary ->
                    BulkUploadStatus.PENDING_APPROVAL.name().equals(savedSummary.getStatus())
            ));
        }

        @Test
        @DisplayName("Should set reviewer comment when provided")
        void processBulkLoanReviewAsync_SetsComment() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();
            bulkLoanRequests.add(createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL));

            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());
            String comment = "Test review comment";

            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(bulkLoanRequests);
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.saveAll(anyList())).thenAnswer(invocation -> {
                List<BulkLoanRequestModel> savedRequests = invocation.getArgument(0);
                savedRequests.forEach(req -> assertEquals(comment, req.getReviewerComment()));
                return savedRequests;
            });

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, comment, mockUserProfile, false);

            verify(bulkLoanRequestRepository).saveAll(anyList());
        }

        @Test
        @DisplayName("Should not set comment when null or empty")
        void processBulkLoanReviewAsync_NullComment() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();
            BulkLoanRequestModel request = createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL);
            request.setReviewerComment(null);
            bulkLoanRequests.add(request);

            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());

            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(bulkLoanRequests);
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.saveAll(anyList())).thenAnswer(invocation -> {
                List<BulkLoanRequestModel> savedRequests = invocation.getArgument(0);
                savedRequests.forEach(req -> assertNull(req.getReviewerComment()));
                return savedRequests;
            });

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, null, mockUserProfile, false);

            verify(bulkLoanRequestRepository).saveAll(anyList());
        }

        @Test
        @DisplayName("Should trigger auto-approve for super user")
        void processBulkLoanReviewAsync_SuperUserAutoApprove() {
            List<BulkLoanRequestModel> bulkLoanRequests = List.of(
                    createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL)
            );
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.VALIDATED.name());

            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(bulkLoanRequests);
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.saveAll(anyList())).thenReturn(bulkLoanRequests);

            // Mock for auto-approve path
            when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("test-token");
            EocDateChangeResponse.Value businessData = createMockBusinessData(LocalDate.now().toString());
            when(camsService.eocDate()).thenReturn(businessData);
            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.PENDING_APPROVAL))
                    .thenReturn(new ArrayList<>()); // Return empty to end auto-approve quickly

            bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, "Test comment", mockUserProfile, true);

            // Verify auto-approve was triggered
            verify(systemUserAuthenticationService).getSystemUserToken();
        }

        @Test
        @DisplayName("Should handle exception gracefully")
        void processBulkLoanReviewAsync_HandlesException() {
            when(bulkLoanRequestRepository.findByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenThrow(new RuntimeException("Database error"));

            // Should not throw exception
            assertDoesNotThrow(() -> bulkLoanProcessorAsync.processBulkLoanReviewAsync(
                    testBatchId, "Test comment", mockUserProfile, false));
        }
    }

    @Nested
    @DisplayName("Process Bulk Loan Requests Async Tests")
    class ProcessBulkLoanRequestsAsyncTests {

        @Test
        @DisplayName("Should handle null loan list gracefully")
        void processBulkLoanRequestsAsync_NullList() {
            assertDoesNotThrow(() -> bulkLoanProcessorAsync.processBulkLoanRequestsAsync(null, null));
        }

        @Test
        @DisplayName("Should handle empty loan list gracefully")
        void processBulkLoanRequestsAsync_EmptyList() {
            assertDoesNotThrow(() -> bulkLoanProcessorAsync.processBulkLoanRequestsAsync(new ArrayList<>(), null));
        }

        @Test
        @DisplayName("Should filter only PENDING status loans for processing")
        void processBulkLoanRequestsAsync_FiltersPendingOnly() {
            List<BulkLoanRequestModel> bulkLoanRequests = List.of(
                    createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING),
                    createMockBulkLoanRequest(testBatchId, LoanStatus.SUCCESSFUL),
                    createMockBulkLoanRequest(testBatchId, LoanStatus.FAILED)
            );

            assertDoesNotThrow(() -> bulkLoanProcessorAsync.processBulkLoanRequestsAsync(bulkLoanRequests, mockUserProfile));

            // Only the PENDING request drives processing; non-PENDING requests are ignored
            verify(bulkLoanSummaryRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should update summary counts and status to FAILED on error")
        void processBulkLoanRequestsAsync_UpdatesSummaryToFailedOnError() {
            List<BulkLoanRequestModel> bulkLoanRequests = new ArrayList<>();
            BulkLoanRequestModel pendingRequest = createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING);
            bulkLoanRequests.add(pendingRequest);

            when(systemUserAuthenticationService.getSystemUserToken())
                    .thenThrow(new RuntimeException("Token retrieval failed"));
            BulkLoanSummaryModel summary = createMockBulkUploadSummary(testBatchId, BulkUploadStatus.PENDING.name());
            when(bulkLoanSummaryRepository.findByBatchId(testBatchId))
                    .thenReturn(Optional.of(summary));
            when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.SUCCESSFUL))
                    .thenReturn(0L);
            when(bulkLoanRequestRepository.countByBatchIdAndStatus(testBatchId, LoanStatus.FAILED))
                    .thenReturn(1L);

            assertDoesNotThrow(() -> bulkLoanProcessorAsync.processBulkLoanRequestsAsync(bulkLoanRequests, mockUserProfile));

            verify(bulkLoanSummaryRepository).save(argThat(savedSummary ->
                    "FAILED".equals(savedSummary.getStatus()) &&
                    savedSummary.getSuccessfulCount() == 0 &&
                    savedSummary.getFailedCount() == 1
            ));
        }
    }

    @Nested
    @DisplayName("Process Bulk Loan Approval Tests")
    class ProcessBulkLoanApprovalTests {

        @Test
        @DisplayName("Should successfully process bulk loan approval")
        void processBulkLoanApproval_Success() {
            try (MockedStatic<TokenContextHolder> tokenContextMock = mockStatic(TokenContextHolder.class)) {
                tokenContextMock.when(TokenContextHolder::getSystemToken).thenReturn("test-token");

                BulkLoanRequestModel bulkLoanRequest = createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING_APPROVAL);
                LoanModel loanModel = createMockLoanModel();
                LocalDate businessDate = LocalDate.now();

                when(commonUtil.generateUniqueLoanAccountNumber(any(BulkLoanRequestModel.class), eq(loanRepository)))
                        .thenReturn("LOAN-001");
                when(loanUploadMapper.mapBulkLoanRequestToLoanModel(any(BulkLoanRequestModel.class), anyString(), any()))
                        .thenReturn(loanModel);
                when(loanRepository.save(any(LoanModel.class))).thenReturn(loanModel);
                when(loanUploadRepaymentScheduleService.calculateLoanEndDate(any(LocalDate.class), anyInt(), anyString()))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(loanUploadRepaymentScheduleService.generateLoanRepaymentScheduleUpload(
                        any(UserProfileDto.class), any(LoanModel.class), any(LocalDate.class), any(BigDecimal.class), anyInt()))
                        .thenReturn(new ArrayList<>());
                when(loanDisbursementService.getLongestDueDateForLoanId(anyList(), any(UUID.class)))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(commonUtil.formulateAccountOpeningRequest(any(LoanModel.class), any(PropConfigs.class)))
                        .thenReturn(new AccountOpeningRequestDto());
                when(accountOpeningClient.openInternalAccount(any(), anyString()))
                        .thenReturn(ResponseEntity.ok(new AccountOpeningResponseDto()));

                assertDoesNotThrow(() -> bulkLoanProcessorAsync.processBulkLoanApproval(
                        bulkLoanRequest, mockUserProfile, "Approval comment", businessDate));

                verify(loanRepository, times(1)).save(any(LoanModel.class));
                verify(bulkLoanRequestRepository).save(any(BulkLoanRequestModel.class));
            }
        }

        @Test
        @DisplayName("Should set loan status to DISBURSED after approval")
        void processBulkLoanApproval_SetsLoanStatusToDisbursed() {
            try (MockedStatic<TokenContextHolder> tokenContextMock = mockStatic(TokenContextHolder.class)) {
                tokenContextMock.when(TokenContextHolder::getSystemToken).thenReturn("test-token");

                BulkLoanRequestModel bulkLoanRequest = createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING_APPROVAL);
                LoanModel loanModel = createMockLoanModel();
                LocalDate businessDate = LocalDate.now();

                when(commonUtil.generateUniqueLoanAccountNumber(any(BulkLoanRequestModel.class), eq(loanRepository)))
                        .thenReturn("LOAN-001");
                when(loanUploadMapper.mapBulkLoanRequestToLoanModel(any(BulkLoanRequestModel.class), anyString(), any()))
                        .thenReturn(loanModel);
                when(loanRepository.save(any(LoanModel.class))).thenAnswer(invocation -> {
                    LoanModel savedLoan = invocation.getArgument(0);
                    return savedLoan;
                });
                when(loanUploadRepaymentScheduleService.calculateLoanEndDate(any(LocalDate.class), anyInt(), anyString()))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(loanUploadRepaymentScheduleService.generateLoanRepaymentScheduleUpload(
                        any(UserProfileDto.class), any(LoanModel.class), any(LocalDate.class), any(BigDecimal.class), anyInt()))
                        .thenReturn(new ArrayList<>());
                when(loanDisbursementService.getLongestDueDateForLoanId(anyList(), any(UUID.class)))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(commonUtil.formulateAccountOpeningRequest(any(LoanModel.class), any(PropConfigs.class)))
                        .thenReturn(new AccountOpeningRequestDto());
                when(accountOpeningClient.openInternalAccount(any(), anyString()))
                        .thenReturn(ResponseEntity.ok(new AccountOpeningResponseDto()));

                bulkLoanProcessorAsync.processBulkLoanApproval(
                        bulkLoanRequest, mockUserProfile, "Approval comment", businessDate);

                verify(loanRepository).save(argThat(loan ->
                        loan.getStatus() == LoanStatus.DISBURSED
                ));
            }
        }

        @Test
        @DisplayName("Should set bulk loan request status to APPROVED")
        void processBulkLoanApproval_SetsBulkLoanRequestStatusToApproved() {
            try (MockedStatic<TokenContextHolder> tokenContextMock = mockStatic(TokenContextHolder.class)) {
                tokenContextMock.when(TokenContextHolder::getSystemToken).thenReturn("test-token");

                BulkLoanRequestModel bulkLoanRequest = createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING_APPROVAL);
                LoanModel loanModel = createMockLoanModel();
                LocalDate businessDate = LocalDate.now();

                when(commonUtil.generateUniqueLoanAccountNumber(any(BulkLoanRequestModel.class), eq(loanRepository)))
                        .thenReturn("LOAN-001");
                when(loanUploadMapper.mapBulkLoanRequestToLoanModel(any(BulkLoanRequestModel.class), anyString(), any()))
                        .thenReturn(loanModel);
                when(loanRepository.save(any(LoanModel.class))).thenReturn(loanModel);
                when(loanUploadRepaymentScheduleService.calculateLoanEndDate(any(LocalDate.class), anyInt(), anyString()))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(loanUploadRepaymentScheduleService.generateLoanRepaymentScheduleUpload(
                        any(UserProfileDto.class), any(LoanModel.class), any(LocalDate.class), any(BigDecimal.class), anyInt()))
                        .thenReturn(new ArrayList<>());
                when(loanDisbursementService.getLongestDueDateForLoanId(anyList(), any(UUID.class)))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(commonUtil.formulateAccountOpeningRequest(any(LoanModel.class), any(PropConfigs.class)))
                        .thenReturn(new AccountOpeningRequestDto());
                when(accountOpeningClient.openInternalAccount(any(), anyString()))
                        .thenReturn(ResponseEntity.ok(new AccountOpeningResponseDto()));

                bulkLoanProcessorAsync.processBulkLoanApproval(
                        bulkLoanRequest, mockUserProfile, "Approval comment", businessDate);

                verify(bulkLoanRequestRepository).save(argThat(request ->
                        request.getStatus() == LoanStatus.APPROVED &&
                        request.getApplicationStage() == LoanActivityState.APPROVED
                ));
            }
        }

        @Test
        @DisplayName("Should throw exception on approval failure")
        void processBulkLoanApproval_ThrowsExceptionOnFailure() {
            BulkLoanRequestModel bulkLoanRequest = createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING_APPROVAL);
            LocalDate businessDate = LocalDate.now();

            when(commonUtil.generateUniqueLoanAccountNumber(any(BulkLoanRequestModel.class), eq(loanRepository)))
                    .thenThrow(new RuntimeException("Failed to generate loan account number"));

            assertThrows(RuntimeException.class, () -> bulkLoanProcessorAsync.processBulkLoanApproval(
                    bulkLoanRequest, mockUserProfile, "Approval comment", businessDate));

            verify(loanRepository, never()).save(any(LoanModel.class));
            verify(bulkLoanRequestRepository).save(argThat(request ->
                    request.getStatus() == LoanStatus.FAILED &&
                            "Failed to process loan approval: Failed to generate loan account number".equals(request.getFailureReason())
            ));
        }

        @Test
        @DisplayName("Should generate unique loan account number")
        void processBulkLoanApproval_GeneratesLoanAccountNumber() {
            try (MockedStatic<TokenContextHolder> tokenContextMock = mockStatic(TokenContextHolder.class)) {
                tokenContextMock.when(TokenContextHolder::getSystemToken).thenReturn("test-token");

                BulkLoanRequestModel bulkLoanRequest = createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING_APPROVAL);
                LoanModel loanModel = createMockLoanModel();
                LocalDate businessDate = LocalDate.now();
                String expectedLoanAccount = "LOAN-001-TEST";

                when(commonUtil.generateUniqueLoanAccountNumber(any(BulkLoanRequestModel.class), eq(loanRepository)))
                        .thenReturn(expectedLoanAccount);
                when(loanUploadMapper.mapBulkLoanRequestToLoanModel(eq(bulkLoanRequest), eq(expectedLoanAccount), any()))
                        .thenReturn(loanModel);
                when(loanRepository.save(any(LoanModel.class))).thenReturn(loanModel);
                when(loanUploadRepaymentScheduleService.calculateLoanEndDate(any(LocalDate.class), anyInt(), anyString()))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(loanUploadRepaymentScheduleService.generateLoanRepaymentScheduleUpload(
                        any(UserProfileDto.class), any(LoanModel.class), any(LocalDate.class), any(BigDecimal.class), anyInt()))
                        .thenReturn(new ArrayList<>());
                when(loanDisbursementService.getLongestDueDateForLoanId(anyList(), any(UUID.class)))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(commonUtil.formulateAccountOpeningRequest(any(LoanModel.class), any(PropConfigs.class)))
                        .thenReturn(new AccountOpeningRequestDto());
                when(accountOpeningClient.openInternalAccount(any(), anyString()))
                        .thenReturn(ResponseEntity.ok(new AccountOpeningResponseDto()));

                bulkLoanProcessorAsync.processBulkLoanApproval(
                        bulkLoanRequest, mockUserProfile, "Approval comment", businessDate);

                verify(commonUtil).generateUniqueLoanAccountNumber(eq(bulkLoanRequest), eq(loanRepository));
                verify(loanUploadMapper).mapBulkLoanRequestToLoanModel(eq(bulkLoanRequest), eq(expectedLoanAccount), any());
            }
        }

        @Test
        @DisplayName("Should mark bulk loan request failed with reason when a critical step fails")
        void processBulkLoanApproval_MarksBulkLoanRequestFailedWhenCriticalStepFails() {
            try (MockedStatic<TokenContextHolder> tokenContextMock = mockStatic(TokenContextHolder.class)) {
                tokenContextMock.when(TokenContextHolder::getSystemToken).thenReturn("test-token");

                BulkLoanRequestModel bulkLoanRequest = createMockBulkLoanRequest(testBatchId, LoanStatus.PENDING_APPROVAL);
                LoanModel loanModel = createMockLoanModel();
                loanModel.setLoanId(UUID.randomUUID());
                LocalDate businessDate = LocalDate.now();

                when(commonUtil.generateUniqueLoanAccountNumber(any(BulkLoanRequestModel.class), eq(loanRepository)))
                        .thenReturn("LOAN-001");
                when(loanUploadMapper.mapBulkLoanRequestToLoanModel(any(BulkLoanRequestModel.class), anyString(), any()))
                        .thenReturn(loanModel);
                when(loanUploadRepaymentScheduleService.calculateLoanEndDate(any(LocalDate.class), anyInt(), anyString()))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(loanUploadRepaymentScheduleService.generateLoanRepaymentScheduleUpload(
                        any(UserProfileDto.class), any(LoanModel.class), any(LocalDate.class), any(BigDecimal.class), anyInt()))
                        .thenReturn(new ArrayList<>());
                when(loanDisbursementService.getLongestDueDateForLoanId(anyList(), any(UUID.class)))
                        .thenReturn(LocalDate.now().plusMonths(12));
                when(commonUtil.formulateAccountOpeningRequest(any(LoanModel.class), any(PropConfigs.class)))
                        .thenReturn(new AccountOpeningRequestDto());
                when(accountOpeningClient.openInternalAccount(any(), anyString()))
                        .thenThrow(new RuntimeException("Account service unavailable"));

                RuntimeException exception = assertThrows(RuntimeException.class, () -> bulkLoanProcessorAsync.processBulkLoanApproval(
                        bulkLoanRequest, mockUserProfile, "Approval comment", businessDate));

                assertTrue(exception.getMessage().contains("Account service unavailable"));
                verify(loanRepository, never()).save(any(LoanModel.class));
                verify(bulkLoanRequestRepository).save(argThat(request ->
                        request.getStatus() == LoanStatus.FAILED &&
                                "Failed to process loan approval: Failed to open internal account: Account service unavailable"
                                        .equals(request.getFailureReason())
                ));
            }
        }
    }

    @Nested
    @DisplayName("Validate Obligor Limit Tests")
    class ValidateObligorLimitTests {

        @Test
        @DisplayName("Should not throw when obligor limit is null")
        void validateObligorLimitNew_NullLimit() {
            when(commonUtil.determineApplicableObligorLimit(anyString(), anyString(), anyString()))
                    .thenReturn(null);

            assertDoesNotThrow(() -> bulkLoanProcessorAsync.validateObligorLimitNew(
                    createMockLoanDto(), "test-token", true));
        }

        private co.peerless.seabaas.dto.LoanDto createMockLoanDto() {
            co.peerless.seabaas.dto.LoanDto loanDto = new co.peerless.seabaas.dto.LoanDto();
            loanDto.setCustomerId("CUST-001");
            loanDto.setPrincipal(BigDecimal.valueOf(100000));
            return loanDto;
        }
    }

    @Nested
    @DisplayName("Convert To Weeks Tests")
    class ConvertToWeeksTests {

        @Test
        @DisplayName("Should convert days to weeks")
        void convertToWeeks_Days() {
            BigDecimal result = BulkLoanProcessorAsync.convertToWeeks(
                    BigDecimal.valueOf(14), LoanTenorPeriod.DAYS, false);
            assertEquals(BigDecimal.valueOf(2).setScale(2), result);
        }

        @Test
        @DisplayName("Should return weeks unchanged")
        void convertToWeeks_Weeks() {
            BigDecimal result = BulkLoanProcessorAsync.convertToWeeks(
                    BigDecimal.valueOf(4), LoanTenorPeriod.WEEKS, false);
            assertEquals(BigDecimal.valueOf(4), result);
        }

        @Test
        @DisplayName("Should convert months to weeks")
        void convertToWeeks_Months() {
            BigDecimal result = BulkLoanProcessorAsync.convertToWeeks(
                    BigDecimal.valueOf(1), LoanTenorPeriod.MONTHS, true);
            // 1 month = 30 days / 7 days per week ≈ 4.29 weeks
            assertTrue(result.compareTo(BigDecimal.valueOf(4)) > 0);
            assertTrue(result.compareTo(BigDecimal.valueOf(5)) < 0);
        }

        @Test
        @DisplayName("Should convert years to weeks with actual/360")
        void convertToWeeks_Years_Actual360() {
            BigDecimal result = BulkLoanProcessorAsync.convertToWeeks(
                    BigDecimal.valueOf(1), LoanTenorPeriod.YEARS, true);
            // 1 year = 360 days / 7 days per week ≈ 51.43 weeks
            assertTrue(result.compareTo(BigDecimal.valueOf(51)) > 0);
            assertTrue(result.compareTo(BigDecimal.valueOf(52)) < 0);
        }

        @Test
        @DisplayName("Should convert hours to weeks")
        void convertToWeeks_Hours() {
            BigDecimal result = BulkLoanProcessorAsync.convertToWeeks(
                    BigDecimal.valueOf(168), LoanTenorPeriod.HOURS, false);
            // 168 hours = 7 days = 1 week
            assertEquals(BigDecimal.valueOf(1).setScale(2), result);
        }
    }

    @Nested
    @DisplayName("Loan Tenor Range Tests")
    class LoanTenorRangeTests {

        @Test
        @DisplayName("Should allow 12 months when product max is rounded up from days")
        void shouldAllowTwelveMonthsAgainstThreeHundredFiftySixDayMaximum() {
            boolean result = CommonUtil.isLoanTenorWithinRange(
                    BigDecimal.valueOf(12), LoanTenorPeriod.MONTHS,
                    BigDecimal.ONE, LoanTenorPeriod.MONTHS,
                    BigDecimal.valueOf(356), LoanTenorPeriod.DAYS,
                    false);

            assertTrue(result);
        }

        @Test
        @DisplayName("Should still reject tenors beyond the rounded mixed-unit maximum")
        void shouldRejectTenorAboveRoundedMixedUnitMaximum() {
            boolean result = CommonUtil.isLoanTenorWithinRange(
                    BigDecimal.valueOf(13), LoanTenorPeriod.MONTHS,
                    BigDecimal.ONE, LoanTenorPeriod.MONTHS,
                    BigDecimal.valueOf(356), LoanTenorPeriod.DAYS,
                    false);

            assertFalse(result);
        }
    }
}

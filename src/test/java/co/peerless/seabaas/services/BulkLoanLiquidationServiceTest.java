package co.peerless.seabaas.services;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.BulkUploadProperties;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.BulkLiquidationSearchCriteria;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.BulkLiquidationBatchResponse;
import co.peerless.seabaas.dto.response.BulkLoanApprovalResponse;
import co.peerless.seabaas.dto.response.DocumentUploadResponse;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LiquidationStatus;
import co.peerless.seabaas.enums.LoanBookingType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRequestUploadRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BulkLoanLiquidationServiceTest {

    @Mock
    private LoggerUtil log;

    @Mock
    private BulkUploadProperties bulkUploadProperties;

    @Mock
    private BulkLoanSummaryRepository bulkLoanSummaryRepository;

    @Mock
    private DocumentUploadClient documentUploadClient;

    @Mock
    private LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository;

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;

    @Mock
    private LoanLiquidationRepository loanLiquidationRepository;

    @Mock
    private LoanLiquidationService loanLiquidationService;

    @Mock
    private BulkLoanLiquidationAsyncProcessor bulkLoanLiquidationAsyncProcessor;

    @InjectMocks
    private BulkLoanLiquidationService bulkLoanLiquidationService;

    @Test
    @DisplayName("Should validate and persist successful bulk liquidation rows")
    void processBulkLiquidationUploadFile_Success() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bulk-liquidation.csv",
                "text/csv",
                ("Loan Account,Loan Liquidation Type,Liquidation Amount,Liquidation Justification,Loan Account Closure Notification\n" +
                        "LM0001,FULL,1000,Customer requested closure,YES\n").getBytes()
        );

        when(bulkUploadProperties.getBatchSize()).thenReturn(100);
        when(documentUploadClient.uploadDocument(any(), eq("AWS_S3"), eq("Others"), eq("LOAN_MANAGEMENT"), eq("")))
                .thenReturn(DocumentUploadResponse.builder()
                        .success(true)
                        .data(DocumentUploadResponse.DocumentData.builder()
                                .id("doc-1")
                                .url("https://example.com/doc-1")
                                .fileName("uploaded.csv")
                                .build())
                        .build());

        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfile);

            List<LoanLiquidationRequestUploadModel> response =
                    bulkLoanLiquidationService.processBulkLiquidationUploadFile(file, LoanTypesEnum.INDIVIDUAL);

            assertEquals(1, response.size());
            assertEquals(LoanStatus.PENDING, response.get(0).getStatus());
            assertEquals("Bulk liquidation upload is pending asynchronous validation", response.get(0).getStatusDescription());

            ArgumentCaptor<BulkLoanSummaryModel> summaryCaptor = ArgumentCaptor.forClass(BulkLoanSummaryModel.class);
            verify(bulkLoanSummaryRepository).save(summaryCaptor.capture());
            assertEquals(LoanBookingType.LIQUIDATION, summaryCaptor.getValue().getLoanBookingType());
            assertEquals(1, summaryCaptor.getValue().getSuccessfulCount());
            assertEquals(0, summaryCaptor.getValue().getFailedCount());
            assertEquals(BulkUploadStatus.VALIDATING.name(), summaryCaptor.getValue().getStatus());
            verify(bulkLoanLiquidationAsyncProcessor).processBulkLiquidationUploadAsync(eq(response.get(0).getBatchId()), eq(userProfile));
        }
    }

    @Test
    @DisplayName("Should queue valid-looking rows for asynchronous validation")
    void processBulkLiquidationUploadFile_InvalidRow() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bulk-liquidation.csv",
                "text/csv",
                ("Loan Account,Loan Liquidation Type,Liquidation Amount,Liquidation Justification,Loan Account Closure Notification\n" +
                        "LM0002,PART,1000,Customer requested partial liquidation,NO\n").getBytes()
        );

        when(bulkUploadProperties.getBatchSize()).thenReturn(100);
        when(documentUploadClient.uploadDocument(any(), eq("AWS_S3"), eq("Others"), eq("LOAN_MANAGEMENT"), eq("")))
                .thenReturn(DocumentUploadResponse.builder()
                        .success(true)
                        .data(DocumentUploadResponse.DocumentData.builder().id("doc-2").url("https://example.com/doc-2").build())
                        .build());

        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfile);

            List<LoanLiquidationRequestUploadModel> response =
                    bulkLoanLiquidationService.processBulkLiquidationUploadFile(file, LoanTypesEnum.INDIVIDUAL);

            assertEquals(1, response.size());
            assertEquals(LoanStatus.PENDING, response.get(0).getStatus());
            assertTrue(response.get(0).getStatusDescription().contains("pending asynchronous validation"));

            ArgumentCaptor<BulkLoanSummaryModel> summaryCaptor = ArgumentCaptor.forClass(BulkLoanSummaryModel.class);
            verify(bulkLoanSummaryRepository).save(summaryCaptor.capture());
            assertEquals(1, summaryCaptor.getValue().getSuccessfulCount());
            assertEquals(0, summaryCaptor.getValue().getFailedCount());
            assertEquals(BulkUploadStatus.VALIDATING.name(), summaryCaptor.getValue().getStatus());
        }
    }

    @Test
    @DisplayName("Should reject files with missing required headers")
    void processBulkLiquidationUploadFile_MissingHeaders() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bulk-liquidation.csv",
                "text/csv",
                ("Loan Account,Liquidation Amount\n" +
                        "LM0002,1000\n").getBytes()
        );

        when(documentUploadClient.uploadDocument(any(), eq("AWS_S3"), eq("Others"), eq("LOAN_MANAGEMENT"), eq("")))
                .thenReturn(DocumentUploadResponse.builder()
                        .success(true)
                        .data(DocumentUploadResponse.DocumentData.builder().id("doc-3").build())
                        .build());

        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfile);

            BadRequestException thrown = assertThrows(BadRequestException.class,
                    () -> bulkLoanLiquidationService.processBulkLiquidationUploadFile(file, LoanTypesEnum.INDIVIDUAL));

            assertTrue(thrown.getMessage().contains("Missing required headers"));
        }
    }

    @Test
    @DisplayName("Should queue unknown loan accounts for asynchronous validation")
    void processBulkLiquidationUploadFile_LoanNotFound() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bulk-liquidation.csv",
                "text/csv",
                ("Loan Account,Loan Liquidation Type,Liquidation Amount,Liquidation Justification,Loan Account Closure Notification\n" +
                        "LM404,FULL,1000,Customer requested closure,YES\n").getBytes()
        );

        when(bulkUploadProperties.getBatchSize()).thenReturn(100);
        when(documentUploadClient.uploadDocument(any(), eq("AWS_S3"), eq("Others"), eq("LOAN_MANAGEMENT"), eq("")))
                .thenReturn(DocumentUploadResponse.builder()
                        .success(true)
                        .data(DocumentUploadResponse.DocumentData.builder().id("doc-4").build())
                        .build());
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfile);

            List<LoanLiquidationRequestUploadModel> response =
                    bulkLoanLiquidationService.processBulkLiquidationUploadFile(file, LoanTypesEnum.INDIVIDUAL);

            assertEquals(1, response.size());
            assertEquals(LoanStatus.PENDING, response.get(0).getStatus());
            assertTrue(response.get(0).getStatusDescription().contains("pending asynchronous validation"));
        }
    }

    @Test
    @DisplayName("Should fail all duplicate loan accounts in the same upload file")
    void processBulkLiquidationUploadFile_DuplicateLoanAccounts() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bulk-liquidation.csv",
                "text/csv",
                ("Loan Account,Loan Liquidation Type,Liquidation Amount,Liquidation Justification,Loan Account Closure Notification\n" +
                        "LM0005,FULL,1000,Customer requested closure,YES\n" +
                        "LM0005,FULL,1000,Customer requested closure,YES\n").getBytes()
        );

        when(bulkUploadProperties.getBatchSize()).thenReturn(100);
        when(documentUploadClient.uploadDocument(any(), eq("AWS_S3"), eq("Others"), eq("LOAN_MANAGEMENT"), eq("")))
                .thenReturn(DocumentUploadResponse.builder()
                        .success(true)
                        .data(DocumentUploadResponse.DocumentData.builder().id("doc-5").build())
                        .build());
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileDto userProfile = new UserProfileDto();
        userProfile.setId(UUID.randomUUID());
        userProfile.setFirstname("Test");
        userProfile.setLastname("User");

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfile);

            List<LoanLiquidationRequestUploadModel> response =
                    bulkLoanLiquidationService.processBulkLiquidationUploadFile(file, LoanTypesEnum.INDIVIDUAL);

            assertEquals(2, response.size());
            assertEquals(LoanStatus.FAILED, response.get(0).getStatus());
            assertEquals(LoanStatus.FAILED, response.get(1).getStatus());
            assertTrue(response.get(0).getStatusDescription().contains("Duplicate record found for loan account in upload file"));
            assertTrue(response.get(1).getStatusDescription().contains("Duplicate record found for loan account in upload file"));
            verify(bulkLoanLiquidationAsyncProcessor, never()).processBulkLiquidationUploadAsync(any(), any());
        }
    }

    @Test
    @DisplayName("Should start bulk liquidation approval asynchronously")
    void processBulkLiquidationApproval_Success() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-batch-001");
        summary.setStatus(BulkUploadStatus.PENDING_APPROVAL.name());

        LoanLiquidationRequestUploadModel fullRequest = new LoanLiquidationRequestUploadModel();
        fullRequest.setBatchId("liq-batch-001");
        fullRequest.setLoanId(UUID.randomUUID());
        fullRequest.setLoanAccount("LM0001");
        fullRequest.setLiquidationType(LiquidationEvent.FULL_LIQUIDATION);
        fullRequest.setLiquidationAmount(new BigDecimal("1000"));
        fullRequest.setLiquidationJustification("Full liquidation");
        fullRequest.setStatus(LoanStatus.SUCCESSFUL);

        LoanLiquidationRequestUploadModel partialRequest = new LoanLiquidationRequestUploadModel();
        partialRequest.setBatchId("liq-batch-001");
        partialRequest.setLoanId(UUID.randomUUID());
        partialRequest.setLoanAccount("LM0002");
        partialRequest.setLiquidationType(LiquidationEvent.PARTIAL_LIQUIDATION);
        partialRequest.setLiquidationAmount(new BigDecimal("500"));
        partialRequest.setLiquidationJustification("Partial liquidation");
        partialRequest.setStatus(LoanStatus.SUCCESSFUL);

        when(bulkLoanSummaryRepository.findByBatchId("liq-batch-001"))
                .thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findByBatchIdAndStatus("liq-batch-001", LoanStatus.PENDING_APPROVAL))
                .thenReturn(List.of(fullRequest, partialRequest));

        UserProfileDto reviewer = new UserProfileDto();
        reviewer.setId(UUID.randomUUID());
        reviewer.setFirstname("Review");
        reviewer.setLastname("User");

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(reviewer);

            BulkLoanApprovalResponse response = bulkLoanLiquidationService.processBulkLiquidationApproval(
                    "liq-batch-001",
                    "APPROVE",
                    "Approved for processing"
            );

            assertEquals(0, response.getApprovedCount());
            assertEquals(0, response.getFailedCount());
            assertEquals(BulkUploadStatus.APPROVING.name(), summary.getStatus());
            verify(bulkLoanLiquidationAsyncProcessor).processBulkLiquidationApprovalAsync("liq-batch-001", "Approved for processing", reviewer);
            verify(bulkLoanSummaryRepository).save(summary);
        }
    }

    @Test
    @DisplayName("Should move validated bulk liquidation rows to pending approval on review")
    void processBulkLiquidationReview_Success() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-batch-001");
        summary.setStatus(BulkUploadStatus.VALIDATED.name());
        summary.setLoanBookingType(LoanBookingType.LIQUIDATION);

        LoanLiquidationRequestUploadModel requestOne = new LoanLiquidationRequestUploadModel();
        requestOne.setBatchId("liq-batch-001");
        requestOne.setLoanAccount("LM0001");
        requestOne.setStatus(LoanStatus.SUCCESSFUL);

        LoanLiquidationRequestUploadModel requestTwo = new LoanLiquidationRequestUploadModel();
        requestTwo.setBatchId("liq-batch-001");
        requestTwo.setLoanAccount("LM0002");
        requestTwo.setStatus(LoanStatus.SUCCESSFUL);

        when(bulkLoanSummaryRepository.findByBatchId("liq-batch-001")).thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findByBatchIdAndStatus("liq-batch-001", LoanStatus.SUCCESSFUL))
                .thenReturn(List.of(requestOne, requestTwo));
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileDto reviewer = new UserProfileDto();
        reviewer.setId(UUID.randomUUID());
        reviewer.setFirstname("Review");
        reviewer.setLastname("User");
        reviewer.setIs_superuser(false);

        BulkLoanApprovalResponse response;
        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(reviewer);

            response = bulkLoanLiquidationService.processBulkLiquidationReview(
                    "liq-batch-001",
                    "Reviewed and ready for approval"
            );
        }

        assertEquals("liq-batch-001", response.getBatchId());
        assertEquals(2, response.getTotalCount());
        assertEquals(LoanStatus.PENDING_APPROVAL, requestOne.getStatus());
        assertEquals(LoanStatus.PENDING_APPROVAL, requestTwo.getStatus());
        assertEquals(BulkUploadStatus.PENDING_APPROVAL.name(), summary.getStatus());
        verify(bulkLoanLiquidationAsyncProcessor, never()).processBulkLiquidationApprovalAsync(any(), any(), any());
    }

    @Test
    @DisplayName("Should auto-approve bulk liquidation review for super user")
    void processBulkLiquidationReview_AutoApprovesForSuperUser() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-batch-001");
        summary.setStatus(BulkUploadStatus.VALIDATED.name());
        summary.setLoanBookingType(LoanBookingType.LIQUIDATION);

        LoanLiquidationRequestUploadModel request = new LoanLiquidationRequestUploadModel();
        request.setBatchId("liq-batch-001");
        request.setLoanAccount("LM0001");
        request.setStatus(LoanStatus.SUCCESSFUL);

        when(bulkLoanSummaryRepository.findByBatchId("liq-batch-001")).thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findByBatchIdAndStatus("liq-batch-001", LoanStatus.SUCCESSFUL))
                .thenReturn(List.of(request));
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileDto reviewer = new UserProfileDto();
        reviewer.setId(UUID.randomUUID());
        reviewer.setFirstname("Super");
        reviewer.setLastname("User");
        reviewer.setIs_superuser(true);

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(reviewer);

            BulkLoanApprovalResponse response = bulkLoanLiquidationService.processBulkLiquidationReview(
                    "liq-batch-001",
                    "Reviewed and ready for approval"
            );

            assertEquals("liq-batch-001", response.getBatchId());
            assertEquals(1, response.getTotalCount());
            assertEquals(LoanStatus.PENDING_APPROVAL, request.getStatus());
            assertEquals(BulkUploadStatus.PENDING_APPROVAL.name(), summary.getStatus());
            verify(bulkLoanLiquidationAsyncProcessor).processBulkLiquidationApprovalAsync(
                    "liq-batch-001",
                    "Reviewed and ready for approval",
                    reviewer
            );
        }
    }

    @Test
    @DisplayName("Should fetch bulk liquidation request rows by batch ID")
    void fetchBulkLiquidationRequestsByBatchId_Success() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-batch-001");
        summary.setLoanBookingType(LoanBookingType.LIQUIDATION);

        LoanLiquidationRequestUploadModel request = new LoanLiquidationRequestUploadModel();
        request.setBatchId("liq-batch-001");
        request.setLoanAccount("LM0001");

        when(bulkLoanSummaryRepository.findByBatchId("liq-batch-001")).thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findAll(org.mockito.ArgumentMatchers.<Specification<LoanLiquidationRequestUploadModel>>any()))
                .thenReturn(List.of(request));

        BulkLiquidationSearchCriteria criteria = BulkLiquidationSearchCriteria.builder()
                .loanAccount("LM0001")
                .build();

        BulkLiquidationBatchResponse response =
                bulkLoanLiquidationService.fetchBulkLiquidationRequestsByBatchId("liq-batch-001", criteria);

        assertNotNull(response.getSummary());
        assertEquals("liq-batch-001", response.getSummary().getBatchId());
        assertEquals(1, response.getItems().size());
        assertEquals("LM0001", response.getItems().get(0).getLoanAccount());
        assertEquals("liq-batch-001", criteria.getBatchId());
        assertEquals(false, criteria.getIsDeleted());
    }
}

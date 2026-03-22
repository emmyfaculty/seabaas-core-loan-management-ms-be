package co.peerless.seabaas.services;

import co.peerless.seabaas.client.dms.DocumentUploadClient;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.BulkUploadProperties;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.BulkLiquidationSearchCriteria;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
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

        LoanModel loan = new LoanModel();
        loan.setLoanId(UUID.randomUUID());
        loan.setLoanAccount("LM0001");
        loan.setLoanTypeName(LoanTypesEnum.INDIVIDUAL.name());
        loan.setStatus(LoanStatus.DISBURSED);
        loan.setCustomerId("cust-001");
        loan.setCustomerName("Jane Doe");
        loan.setCustomerNumber("0001");
        loan.setProductName("Personal Loan");
        when(loanRepository.findByLoanAccountIn(argThat(accounts -> accounts.size() == 1 && accounts.contains("LM0001"))))
                .thenReturn(List.of(loan));
        when(loanLiquidationRepository.findByLoanIdAndStatusAndLiquidationEvent(
                loan.getLoanId(), LiquidationStatus.PENDING_APPROVAL, LiquidationEvent.FULL_LIQUIDATION))
                .thenReturn(Optional.empty());

        LoanOutstandingBalanceDto outstandingBalanceDto = new LoanOutstandingBalanceDto();
        outstandingBalanceDto.setTotalPrincipalOwed(new BigDecimal("800"));
        outstandingBalanceDto.setTotalInterestAccrued(new BigDecimal("200"));
        outstandingBalanceDto.setTotalOutstandingAmountOwed(new BigDecimal("1000"));
        when(loanOutstandingBalanceCalculator.calculate(loan, true)).thenReturn(outstandingBalanceDto);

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
            assertEquals(LoanStatus.VALIDATED, response.get(0).getStatus());
            assertEquals("Validation successful", response.get(0).getStatusDescription());

            ArgumentCaptor<BulkLoanSummaryModel> summaryCaptor = ArgumentCaptor.forClass(BulkLoanSummaryModel.class);
            verify(bulkLoanSummaryRepository).save(summaryCaptor.capture());
            assertEquals(LoanBookingType.LIQUIDATION, summaryCaptor.getValue().getLoanBookingType());
            assertEquals(1, summaryCaptor.getValue().getSuccessfulCount());
            assertEquals(0, summaryCaptor.getValue().getFailedCount());
            verify(loanRepository, never()).findByLoanAccount("LM0001");
        }
    }

    @Test
    @DisplayName("Should mark invalid liquidation rows as failed and still persist batch")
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

        LoanModel loan = new LoanModel();
        loan.setLoanId(UUID.randomUUID());
        loan.setLoanAccount("LM0002");
        loan.setLoanTypeName(LoanTypesEnum.INDIVIDUAL.name());
        loan.setStatus(LoanStatus.DISBURSED);
        when(loanRepository.findByLoanAccountIn(argThat(accounts -> accounts.size() == 1 && accounts.contains("LM0002"))))
                .thenReturn(List.of(loan));
        when(loanLiquidationRepository.findByLoanIdAndStatusAndLiquidationEvent(
                loan.getLoanId(), LiquidationStatus.PENDING_APPROVAL, LiquidationEvent.PARTIAL_LIQUIDATION))
                .thenReturn(Optional.empty());

        LoanOutstandingBalanceDto outstandingBalanceDto = new LoanOutstandingBalanceDto();
        outstandingBalanceDto.setTotalPrincipalOwed(new BigDecimal("700"));
        outstandingBalanceDto.setTotalInterestAccrued(new BigDecimal("300"));
        outstandingBalanceDto.setTotalOutstandingAmountOwed(new BigDecimal("1000"));
        when(loanOutstandingBalanceCalculator.calculate(loan, true)).thenReturn(outstandingBalanceDto);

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
            assertEquals(LoanStatus.FAILED, response.get(0).getStatus());
            assertTrue(response.get(0).getStatusDescription().contains("liquidation amount not less than total outstanding amount"));

            ArgumentCaptor<BulkLoanSummaryModel> summaryCaptor = ArgumentCaptor.forClass(BulkLoanSummaryModel.class);
            verify(bulkLoanSummaryRepository).save(summaryCaptor.capture());
            assertEquals(0, summaryCaptor.getValue().getSuccessfulCount());
            assertEquals(1, summaryCaptor.getValue().getFailedCount());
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
    @DisplayName("Should fail row cleanly when loan account does not exist")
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
        when(loanRepository.findByLoanAccountIn(argThat(accounts -> accounts.size() == 1 && accounts.contains("LM404"))))
                .thenReturn(List.of());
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
            assertEquals(LoanStatus.FAILED, response.get(0).getStatus());
            assertTrue(response.get(0).getStatusDescription().contains("Loan account not found"));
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
        when(loanRepository.findByLoanAccountIn(argThat(accounts -> accounts.size() == 1 && accounts.contains("LM0005"))))
                .thenReturn(List.of());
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
            verify(loanOutstandingBalanceCalculator, never()).calculate(any(), eq(true));
        }
    }

    @Test
    @DisplayName("Should process full and partial bulk liquidation approvals separately")
    void processBulkLiquidationApproval_Success() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-batch-001");
        summary.setStatus(BulkUploadStatus.VALIDATED.name());

        LoanLiquidationRequestUploadModel fullRequest = new LoanLiquidationRequestUploadModel();
        fullRequest.setBatchId("liq-batch-001");
        fullRequest.setLoanId(UUID.randomUUID());
        fullRequest.setLoanAccount("LM0001");
        fullRequest.setLiquidationType(LiquidationEvent.FULL_LIQUIDATION);
        fullRequest.setLiquidationAmount(new BigDecimal("1000"));
        fullRequest.setLiquidationJustification("Full liquidation");
        fullRequest.setStatus(LoanStatus.VALIDATED);

        LoanLiquidationRequestUploadModel partialRequest = new LoanLiquidationRequestUploadModel();
        partialRequest.setBatchId("liq-batch-001");
        partialRequest.setLoanId(UUID.randomUUID());
        partialRequest.setLoanAccount("LM0002");
        partialRequest.setLiquidationType(LiquidationEvent.PARTIAL_LIQUIDATION);
        partialRequest.setLiquidationAmount(new BigDecimal("500"));
        partialRequest.setLiquidationJustification("Partial liquidation");
        partialRequest.setStatus(LoanStatus.VALIDATED);

        LoanLiquidationModel fullLiquidationModel = new LoanLiquidationModel();
        fullLiquidationModel.setLoanRequestId(UUID.randomUUID());

        LoanLiquidationModel partialLiquidationModel = new LoanLiquidationModel();
        partialLiquidationModel.setLoanRequestId(UUID.randomUUID());

        when(bulkLoanSummaryRepository.findByBatchIdAndStatus("liq-batch-001", BulkUploadStatus.VALIDATED.name()))
                .thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findByBatchIdAndStatus("liq-batch-001", LoanStatus.VALIDATED))
                .thenReturn(List.of(fullRequest, partialRequest));
        when(loanLiquidationService.createLiquidationRequestForBulkApproval(fullRequest))
                .thenReturn(fullLiquidationModel);
        when(loanLiquidationService.createLiquidationRequestForBulkApproval(partialRequest))
                .thenReturn(partialLiquidationModel);
        when(loanLiquidationService.reviewFullLoanLiquidation(any()))
                .thenReturn(new ResponseBodyWrapperDto<>(null, "Full Loan Prepayment request approved"));
        when(loanLiquidationService.reviewPartialLoanLiquidation(any()))
                .thenReturn(new ResponseBodyWrapperDto<>(null, "Partial Loan Prepayment request approved."));
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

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

            assertEquals(2, response.getApprovedCount());
            assertEquals(0, response.getFailedCount());
            assertEquals(LoanStatus.APPROVED, fullRequest.getStatus());
            assertEquals(LoanStatus.APPROVED, partialRequest.getStatus());
            verify(loanLiquidationService).reviewFullLoanLiquidation(any());
            verify(loanLiquidationService).reviewPartialLoanLiquidation(any());
            verify(bulkLoanSummaryRepository).save(summary);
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

        List<LoanLiquidationRequestUploadModel> response =
                bulkLoanLiquidationService.fetchBulkLiquidationRequestsByBatchId("liq-batch-001", criteria);

        assertEquals(1, response.size());
        assertEquals("LM0001", response.get(0).getLoanAccount());
        assertEquals("liq-batch-001", criteria.getBatchId());
        assertEquals(false, criteria.getIsDeleted());
    }
}

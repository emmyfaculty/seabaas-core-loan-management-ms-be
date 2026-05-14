package co.peerless.seabaas.services;

import co.peerless.seabaas.client.auth.SystemUserAuthenticationService;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.enums.BulkUploadStatus;
import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LiquidationStatus;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.model.lms.BulkLoanSummaryModel;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanLiquidationRequestUploadModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.repository.lms.BulkLoanSummaryRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRequestUploadRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.util.LoggerUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BulkLoanLiquidationAsyncProcessorTest {

    @Mock
    private LoggerUtil log;

    @Mock
    private BulkLoanSummaryRepository bulkLoanSummaryRepository;

    @Mock
    private LoanLiquidationRequestUploadRepository loanLiquidationRequestUploadRepository;

    @Mock
    private LoanLiquidationService loanLiquidationService;

    @Mock
    private SystemUserAuthenticationService systemUserAuthenticationService;

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;

    @Mock
    private LoanLiquidationRepository loanLiquidationRepository;

    @InjectMocks
    private BulkLoanLiquidationAsyncProcessor bulkLoanLiquidationAsyncProcessor;

    @Test
    @DisplayName("Should complete bulk liquidation approval asynchronously with system token")
    void processBulkLiquidationApprovalAsync_Success() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-batch-001");
        summary.setStatus(BulkUploadStatus.APPROVING.name());

        LoanLiquidationRequestUploadModel fullRequest = new LoanLiquidationRequestUploadModel();
        fullRequest.setBatchId("liq-batch-001");
        fullRequest.setLoanAccount("LM0001");
        fullRequest.setLiquidationType(LiquidationEvent.FULL_LIQUIDATION);
        fullRequest.setStatus(LoanStatus.PENDING_APPROVAL);

        LoanLiquidationRequestUploadModel partialRequest = new LoanLiquidationRequestUploadModel();
        partialRequest.setBatchId("liq-batch-001");
        partialRequest.setLoanAccount("LM0002");
        partialRequest.setLiquidationType(LiquidationEvent.PARTIAL_LIQUIDATION);
        partialRequest.setStatus(LoanStatus.PENDING_APPROVAL);

        LoanLiquidationModel fullLiquidationModel = new LoanLiquidationModel();
        fullLiquidationModel.setLoanRequestId(UUID.randomUUID());

        LoanLiquidationModel partialLiquidationModel = new LoanLiquidationModel();
        partialLiquidationModel.setLoanRequestId(UUID.randomUUID());

        UserProfileDto approver = new UserProfileDto();
        approver.setId(UUID.randomUUID());
        approver.setFirstname("Actual");
        approver.setLastname("Approver");
        approver.setPermissions(List.of("AUTHORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS"));
        AtomicReference<Object> capturedPrincipal = new AtomicReference<>();
        AtomicReference<Object> capturedCredentials = new AtomicReference<>();

        when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("system-token");
        when(bulkLoanSummaryRepository.findByBatchId("liq-batch-001")).thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findByBatchIdAndStatus("liq-batch-001", LoanStatus.PENDING_APPROVAL))
                .thenReturn(List.of(fullRequest, partialRequest));
        when(loanLiquidationService.createLiquidationRequestForBulkApproval(fullRequest)).thenReturn(fullLiquidationModel);
        when(loanLiquidationService.createLiquidationRequestForBulkApproval(partialRequest)).thenReturn(partialLiquidationModel);
        when(loanLiquidationService.reviewFullLoanLiquidation(any(RequestReviewDto.class)))
                .thenAnswer(invocation -> {
                    capturedPrincipal.set(SecurityContextHolder.getContext().getAuthentication().getPrincipal());
                    capturedCredentials.set(SecurityContextHolder.getContext().getAuthentication().getCredentials());
                    return new ResponseBodyWrapperDto<>(null, "Full Loan Prepayment request approved");
                });
        when(loanLiquidationService.reviewPartialLoanLiquidation(any(RequestReviewDto.class)))
                .thenReturn(new ResponseBodyWrapperDto<>(null, "Partial Loan Prepayment request approved."));
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        bulkLoanLiquidationAsyncProcessor.processBulkLiquidationApprovalAsync("liq-batch-001", "Approved", approver);

        assertEquals(LoanStatus.APPROVED, fullRequest.getStatus());
        assertEquals(LoanStatus.APPROVED, partialRequest.getStatus());

        ArgumentCaptor<BulkLoanSummaryModel> summaryCaptor = ArgumentCaptor.forClass(BulkLoanSummaryModel.class);
        verify(bulkLoanSummaryRepository, org.mockito.Mockito.atLeastOnce()).save(summaryCaptor.capture());
        BulkLoanSummaryModel savedSummary = summaryCaptor.getValue();
        assertEquals(BulkUploadStatus.APPROVED.name(), savedSummary.getStatus());
        assertEquals(2, savedSummary.getSuccessfulCount());
        assertEquals(0, savedSummary.getFailedCount());
        assertEquals(approver, capturedPrincipal.get());
        assertEquals("system-token", capturedCredentials.get());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Should mark pending liquidation requests and loan liquidation records as failed when async approval aborts")
    void processBulkLiquidationApprovalAsync_MarksPendingLoanLiquidationAsDeclinedOnFailure() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-batch-fail-001");
        summary.setStatus(BulkUploadStatus.APPROVING.name());

        UUID loanId = UUID.randomUUID();
        LoanLiquidationRequestUploadModel request = new LoanLiquidationRequestUploadModel();
        request.setBatchId("liq-batch-fail-001");
        request.setLoanId(loanId);
        request.setLoanAccount("LM0003");
        request.setLiquidationType(LiquidationEvent.FULL_LIQUIDATION);
        request.setStatus(LoanStatus.PENDING_APPROVAL);

        LoanLiquidationModel liquidationModel = new LoanLiquidationModel();
        liquidationModel.setLoanId(loanId);
        liquidationModel.setStatus(LiquidationStatus.PENDING_APPROVAL);
        liquidationModel.setLiquidationEvent(LiquidationEvent.FULL_LIQUIDATION);

        UserProfileDto approver = new UserProfileDto();
        approver.setId(UUID.randomUUID());
        approver.setFirstname("Fail");
        approver.setLastname("Approver");
        approver.setPermissions(List.of("AUTHORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS"));

        when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("system-token");
        when(bulkLoanSummaryRepository.findByBatchId("liq-batch-fail-001")).thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findByBatchIdAndStatus("liq-batch-fail-001", LoanStatus.PENDING_APPROVAL))
                .thenThrow(new RuntimeException("approval lookup failed"))
                .thenReturn(List.of(request));
        when(loanLiquidationRepository.findByLoanIdAndStatusAndLiquidationEvent(
                loanId, LiquidationStatus.PENDING_APPROVAL, LiquidationEvent.FULL_LIQUIDATION))
                .thenReturn(Optional.of(liquidationModel));
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(loanLiquidationRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        bulkLoanLiquidationAsyncProcessor.processBulkLiquidationApprovalAsync("liq-batch-fail-001", "Approved", approver);

        assertEquals(LoanStatus.FAILED, request.getStatus());
        assertEquals(LiquidationStatus.DECLINED, liquidationModel.getStatus());
        assertEquals(BulkUploadStatus.FAILED.name(), summary.getStatus());
        assertEquals(1, summary.getFailedCount());
        assertEquals(0, summary.getSuccessfulCount());
        verify(loanLiquidationRepository, times(1)).saveAll(List.of(liquidationModel));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Should validate bulk liquidation upload asynchronously with uploader details and system token")
    void processBulkLiquidationUploadAsync_Success() {
        BulkLoanSummaryModel summary = new BulkLoanSummaryModel();
        summary.setBatchId("liq-upload-001");
        summary.setStatus(BulkUploadStatus.VALIDATING.name());
        summary.setTotalCount(1);

        LoanLiquidationRequestUploadModel request = new LoanLiquidationRequestUploadModel();
        request.setBatchId("liq-upload-001");
        request.setLoanAccount("LM0001");
        request.setLoanType("INDIVIDUAL");
        request.setLiquidationType(LiquidationEvent.FULL_LIQUIDATION);
        request.setLiquidationAmount(new java.math.BigDecimal("1000"));
        request.setStatus(LoanStatus.PENDING);

        LoanModel loan = new LoanModel();
        loan.setLoanId(UUID.randomUUID());
        loan.setLoanAccount("LM0001");
        loan.setLoanTypeName("INDIVIDUAL");
        loan.setStatus(LoanStatus.DISBURSED);
        loan.setCustomerId("cust-001");
        loan.setCustomerName("Jane Doe");
        loan.setCustomerNumber("0001");
        loan.setProductName("Personal Loan");

        LoanOutstandingBalanceDto outstandingBalanceDto = new LoanOutstandingBalanceDto();
        outstandingBalanceDto.setTotalPrincipalOwed(new java.math.BigDecimal("800"));
        outstandingBalanceDto.setTotalInterestAccrued(new java.math.BigDecimal("200"));
        outstandingBalanceDto.setTotalOutstandingAmountOwed(new java.math.BigDecimal("1000"));

        UserProfileDto uploader = new UserProfileDto();
        uploader.setId(UUID.randomUUID());
        uploader.setFirstname("Upload");
        uploader.setLastname("User");
        uploader.setPermissions(List.of("INITIATE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS"));

        AtomicReference<Object> capturedPrincipal = new AtomicReference<>();
        AtomicReference<Object> capturedCredentials = new AtomicReference<>();

        when(systemUserAuthenticationService.getSystemUserToken()).thenReturn("system-token");
        when(bulkLoanSummaryRepository.findByBatchId("liq-upload-001")).thenReturn(Optional.of(summary));
        when(loanLiquidationRequestUploadRepository.findByBatchIdAndStatus("liq-upload-001", LoanStatus.PENDING))
                .thenReturn(List.of(request));
        when(loanLiquidationRequestUploadRepository.countByBatchIdAndStatus("liq-upload-001", LoanStatus.SUCCESSFUL))
                .thenReturn(1L);
        when(loanLiquidationRequestUploadRepository.countByBatchIdAndStatus("liq-upload-001", LoanStatus.FAILED))
                .thenReturn(0L);
        when(loanRepository.findByLoanAccountIn(List.of("LM0001"))).thenReturn(List.of(loan));
        when(loanOutstandingBalanceCalculator.calculate(loan, true)).thenAnswer(invocation -> {
            capturedPrincipal.set(SecurityContextHolder.getContext().getAuthentication().getPrincipal());
            capturedCredentials.set(SecurityContextHolder.getContext().getAuthentication().getCredentials());
            return outstandingBalanceDto;
        });
        when(loanLiquidationRepository.findByLoanIdAndStatusAndLiquidationEvent(
                loan.getLoanId(), LiquidationStatus.PENDING_APPROVAL, LiquidationEvent.FULL_LIQUIDATION))
                .thenReturn(Optional.empty());
        when(loanLiquidationRequestUploadRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        bulkLoanLiquidationAsyncProcessor.processBulkLiquidationUploadAsync("liq-upload-001", uploader);

        assertEquals(LoanStatus.SUCCESSFUL, request.getStatus());
        assertEquals("cust-001", request.getCustomerId());
        assertEquals(loan.getLoanId(), request.getLoanId());
        assertEquals(uploader, capturedPrincipal.get());
        assertEquals("system-token", capturedCredentials.get());

        ArgumentCaptor<BulkLoanSummaryModel> summaryCaptor = ArgumentCaptor.forClass(BulkLoanSummaryModel.class);
        verify(bulkLoanSummaryRepository, org.mockito.Mockito.atLeastOnce()).save(summaryCaptor.capture());
        BulkLoanSummaryModel savedSummary = summaryCaptor.getValue();
        assertEquals(BulkUploadStatus.VALIDATED.name(), savedSummary.getStatus());
        assertEquals(1, savedSummary.getSuccessfulCount());
        assertEquals(0, savedSummary.getFailedCount());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}

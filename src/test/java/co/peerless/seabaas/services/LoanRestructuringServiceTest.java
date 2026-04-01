package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.dms.CollateralDocumentsClient;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.tax.TaxDetailRetriever;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.corporate.services.CorporateLoanService;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.request.LoanCheckerRequestDto;
import co.peerless.seabaas.dto.request.LoanRestructureRequestDto;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.LoanResponseDto;
import co.peerless.seabaas.dto.response.LoanRestructureHistoryResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.RestructuringStatus;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.LoanLiquidationException;
import co.peerless.seabaas.exceptions.LoanRestructuringException;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanRestructuring;
import co.peerless.seabaas.repository.lms.AdditionalFacilityDetailsRepo;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanAssetRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanRestructuringRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.modelmapper.ModelMapper;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanRestructuringServiceTest {

    @Mock
    private LoanRepository loanRepository;
    @Mock
    private LoanRequestRepository loanRequestRepository;
    @Mock
    private LoanService loanService;
    @Mock
    private CorporateLoanService corporateLoanService;
    @Mock
    private LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    @Mock
    private ModelMapper modelMapper;
    @Mock
    private LoanRestructuringRepository loanRestructuringRepository;
    @Mock
    private SystemsAuditUtil systemsAuditUtil;
    @Mock
    private AuditLogPublisherService auditLogPublisherService;
    @Mock
    private LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    @Mock
    private LoanDisbursementService loanDisbursementService;
    @Mock
    private LoanActivityRepository loanActivityRepository;
    @Mock
    private RetrieveProductCreditFactoryDetails productDetails;
    @Mock
    private LoanAssetRepository loanAssetRepository;
    @Mock
    private PropConfigs propConfigs;
    @Mock
    private ChargeService chargeService;
    @Mock
    private TaxDetailRetriever taxDetailRetriever;
    @Mock
    private CollateralDocumentsClient collateralDocumentsClient;
    @Mock
    private AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    @Mock
    private CommonUtil commonUtil;
    @Mock
    private EmailNotificationService emailNotificationService;
    @Mock
    private CamsService camsService;

    @InjectMocks
    private LoanRestructuringService service;

    @Test
    void fetchLoanRestructuringByLoanId_returnsMappedHistoryList() {
        UUID loanId = UUID.randomUUID();
        LoanRestructuring first = new LoanRestructuring();
        LoanRestructuring second = new LoanRestructuring();

        LoanRestructureHistoryResponseDto firstDto = new LoanRestructureHistoryResponseDto();
        LoanRestructureHistoryResponseDto secondDto = new LoanRestructureHistoryResponseDto();

        when(loanRestructuringRepository.findByLoanIdOrOldLoanId(loanId)).thenReturn(List.of(first, second));
        when(modelMapper.map(first, LoanRestructureHistoryResponseDto.class)).thenReturn(firstDto);
        when(modelMapper.map(second, LoanRestructureHistoryResponseDto.class)).thenReturn(secondDto);

        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> response =
                service.fetchLoanRestructuringByLoanId(loanId);

        assertNotNull(response);
        assertEquals("0", response.getStatus().getStatusCode());
        assertEquals("Success", response.getStatus().getStatusDesc());
        assertEquals(2, response.getData().size());
        assertEquals(firstDto, response.getData().get(0));
        assertEquals(secondDto, response.getData().get(1));
        verify(modelMapper).map(first, LoanRestructureHistoryResponseDto.class);
        verify(modelMapper).map(second, LoanRestructureHistoryResponseDto.class);
    }

    @Test
    void fetchLoanRestructuringByLoanId_returnsEmptyListWhenNoHistoryFound() {
        UUID loanId = UUID.randomUUID();
        when(loanRestructuringRepository.findByLoanIdOrOldLoanId(loanId)).thenReturn(Collections.emptyList());

        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> response =
                service.fetchLoanRestructuringByLoanId(loanId);

        assertNotNull(response);
        assertEquals("0", response.getStatus().getStatusCode());
        assertEquals("Success", response.getStatus().getStatusDesc());
        assertEquals(0, response.getData().size());
        verifyNoInteractions(modelMapper);
    }

    @Test
    void fetchLoanRestructuringByRequestId_returnsMappedHistoryWhenPresent() {
        UUID requestId = UUID.randomUUID();
        LoanRestructuring restructuring = new LoanRestructuring();
        LoanRestructureHistoryResponseDto dto = new LoanRestructureHistoryResponseDto();

        when(loanRestructuringRepository.findByLoanRequestId(requestId)).thenReturn(Optional.of(restructuring));
        when(modelMapper.map(restructuring, LoanRestructureHistoryResponseDto.class)).thenReturn(dto);

        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> response =
                service.fetchLoanRestructuringByRequestId(requestId);

        assertNotNull(response);
        assertEquals("0", response.getStatus().getStatusCode());
        assertEquals("Success", response.getStatus().getStatusDesc());
        assertEquals(1, response.getData().size());
        assertEquals(dto, response.getData().get(0));
        verify(modelMapper).map(restructuring, LoanRestructureHistoryResponseDto.class);
    }

    @Test
    void fetchLoanRestructuringByRequestId_returnsEmptyListWhenAbsent() {
        UUID requestId = UUID.randomUUID();
        when(loanRestructuringRepository.findByLoanRequestId(requestId)).thenReturn(Optional.empty());

        ResponseBodyWrapperDto<List<LoanRestructureHistoryResponseDto>> response =
                service.fetchLoanRestructuringByRequestId(requestId);

        assertNotNull(response);
        assertEquals("0", response.getStatus().getStatusCode());
        assertEquals("Success", response.getStatus().getStatusDesc());
        assertEquals(0, response.getData().size());
        verifyNoInteractions(modelMapper);
    }

    @Test
    void createResponseStatusDto_returnsSuccessStatus() {
        ResponseStatusDto status = service.createResponseStatusDto();

        assertNotNull(status);
        assertEquals("0", status.getStatusCode());
        assertEquals("Success", status.getStatusDesc());
    }

    @Test
    void requestLoanRestructuring_throwsWhenPendingRestructureExists() {
        UUID loanId = UUID.randomUUID();
        LoanRestructureRequestDto request = buildValidRestructureRequest(loanId);
        LoanRestructuring pending = new LoanRestructuring();

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setIs_superuser(true);
        userProfileDto.setPermissions(List.of());

        when(loanRestructuringRepository.findByOldLoanIdAndStatus(loanId, RestructuringStatus.PENDING))
                .thenReturn(Optional.of(pending));

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            LoanRestructuringException ex = assertThrows(
                    LoanRestructuringException.class,
                    () -> service.requestLoanRestructuring(request)
            );

            assertEquals(HttpStatus.BAD_REQUEST, ex.getHttpStatus());
            assertEquals("There is a pending restructure request on this loan", ex.getMessage());
            verifyNoInteractions(loanRepository);
        }
    }

    @Test
    void requestLoanRestructuring_throwsWhenUserLacksRequestAuthority() {
        UUID loanId = UUID.randomUUID();
        LoanRestructureRequestDto request = buildValidRestructureRequest(loanId);

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setIs_superuser(false);
        userProfileDto.setPermissions(List.of("SOME_OTHER_PERMISSION"));

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            LoanRestructuringException ex = assertThrows(
                    LoanRestructuringException.class,
                    () -> service.requestLoanRestructuring(request)
            );

            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ex.getHttpStatus());
            assertNotNull(ex.getCause());
            assertEquals(LoanLiquidationException.class, ex.getCause().getClass());
        }
    }

    @Test
    void requestLoanRestructuring_throwsWhenNewPrincipalIsLessThanOutstandingBalance() {
        UUID loanId = UUID.randomUUID();
        LoanRestructureRequestDto request = buildValidRestructureRequest(loanId);
        request.setNewPrincipal(new BigDecimal("900"));
        request.setOutstandingBalance(new BigDecimal("1000"));

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setIs_superuser(true);
        userProfileDto.setPermissions(List.of());

        LoanModel disbursedLoan = new LoanModel();
        disbursedLoan.setLoanId(loanId);
        disbursedLoan.setStatus(LoanStatus.DISBURSED);

        when(loanRestructuringRepository.findByOldLoanIdAndStatus(loanId, RestructuringStatus.PENDING))
                .thenReturn(Optional.empty());
        when(loanRepository.findByLoanId(loanId)).thenReturn(Optional.of(disbursedLoan));

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> service.requestLoanRestructuring(request)
            );

            assertEquals("New principal must be equal or greater than the outstanding balance", ex.getMessage());
        }
    }

    @Test
    void requestLoanRestructuring_throwsWhenOutstandingBalanceDoesNotMatchSystemValue() {
        UUID loanId = UUID.randomUUID();
        LoanRestructureRequestDto request = buildValidRestructureRequest(loanId);
        request.setOutstandingBalance(new BigDecimal("1000"));
        request.setNewPrincipal(new BigDecimal("1200"));

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setIs_superuser(true);
        userProfileDto.setPermissions(List.of());

        LoanModel disbursedLoan = new LoanModel();
        disbursedLoan.setLoanId(loanId);
        disbursedLoan.setStatus(LoanStatus.DISBURSED);

        LoanOutstandingBalanceDto calculatorResponse = new LoanOutstandingBalanceDto();
        calculatorResponse.setTotalOutstandingAmountOwed(new BigDecimal("999"));

        when(loanRestructuringRepository.findByOldLoanIdAndStatus(loanId, RestructuringStatus.PENDING))
                .thenReturn(Optional.empty());
        when(loanRepository.findByLoanId(loanId)).thenReturn(Optional.of(disbursedLoan));
        when(loanOutstandingBalanceCalculator.calculate(disbursedLoan, true)).thenReturn(calculatorResponse);

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            LoanRestructuringException ex = assertThrows(
                    LoanRestructuringException.class,
                    () -> service.requestLoanRestructuring(request)
            );

            assertEquals(HttpStatus.NOT_ACCEPTABLE, ex.getHttpStatus());
            assertEquals("Incorrect outstanding balance. Kindly check the outstanding balance entered", ex.getMessage());
        }
    }

    @Test
    void requestLoanRestructuring_throwsWhenBulletTypeMissingForBulletPattern() {
        UUID loanId = UUID.randomUUID();
        LoanRestructureRequestDto request = buildValidRestructureRequest(loanId);
        request.setRepaymentPattern(LoanRepaymentPattern.BULLET);
        request.setBulletType(null);

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setIs_superuser(true);
        userProfileDto.setPermissions(List.of());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> service.requestLoanRestructuring(request)
            );

            assertEquals("bulletType cannot be null when a BULLET loan-repayment pattern is selected.", ex.getMessage());
        }
    }

    @Test
    void requestLoanRestructuring_throwsWhenSlabRepaymentStartDateIsInPast() {
        UUID loanId = UUID.randomUUID();
        LoanRestructureRequestDto request = buildValidRestructureRequest(loanId);
        request.setIsSlab(true);
        request.setRepaymentStartDate(LocalDate.now().minusDays(1));

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setIs_superuser(true);
        userProfileDto.setPermissions(List.of());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> service.requestLoanRestructuring(request)
            );

            assertEquals("Repayment start date cannot be before today", ex.getMessage());
        }
    }

    @Test
    void requestLoanRestructuring_wrapsUnexpectedExceptionsAsInternalServerError() {
        UUID loanId = UUID.randomUUID();
        LoanRestructureRequestDto request = buildValidRestructureRequest(loanId);

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setIs_superuser(true);
        userProfileDto.setPermissions(List.of());

        when(loanRestructuringRepository.findByOldLoanIdAndStatus(loanId, RestructuringStatus.PENDING))
                .thenThrow(new RuntimeException("db unavailable"));

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            LoanRestructuringException ex = assertThrows(
                    LoanRestructuringException.class,
                    () -> service.requestLoanRestructuring(request)
            );

            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ex.getHttpStatus());
            assertTrue(ex.getMessage().contains("An unexpected error occurred while processing the loan restructuring request"));
            assertNotNull(ex.getCause());
        }
    }

    @Test
    void reviewLoanRestructuring_handlesEmptyBranchCodeList() {
        UUID requestId = UUID.randomUUID();
        UUID oldLoanId = UUID.randomUUID();
        UUID reviewedLoanId = UUID.randomUUID();
        LoanCheckerRequestDto request = buildReviewRequest(requestId, LoanActivityState.IN_ISSUE);

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto = buildReviewingUserProfile(true, Collections.emptyList());

        LoanRestructuring loanRestructuring = new LoanRestructuring();
        loanRestructuring.setOldLoanId(oldLoanId);
        loanRestructuring.setGenerateAccount(false);

        LoanRequestModel loanRequestModel = new LoanRequestModel();
        loanRequestModel.setLoanTypeName("INDIVIDUAL");

        LoanModel oldLoan = buildDisbursedLoan(oldLoanId, "OLD-LOAN-ACCOUNT");
        LoanModel reviewedLoan = buildDisbursedLoan(reviewedLoanId, "NEW-LOAN-ACCOUNT");
        LoanOutstandingBalanceDto outstandingBalanceDto = buildOutstandingBalanceDto(oldLoanId);
        LoanResponseBodyDto loanResponseBodyDto = buildLoanResponseBodyDto(requestId, reviewedLoanId);
        LoanRepaymentScheduleModel repaymentScheduleModel = buildRepaymentSchedule(reviewedLoanId, LocalDate.now().plusMonths(1));

        when(loanRestructuringRepository.findByLoanRequestId(requestId)).thenReturn(Optional.of(loanRestructuring));
        when(loanRequestRepository.findByRequestIdAndStatus(requestId, LoanStatus.PENDING_APPROVAL))
                .thenReturn(List.of(loanRequestModel));
        when(loanRepository.findByLoanId(oldLoanId)).thenReturn(Optional.of(oldLoan));
        when(loanRepository.findByLoanId(reviewedLoanId)).thenReturn(Optional.of(reviewedLoan));
        when(loanOutstandingBalanceCalculator.calculate(oldLoan, true)).thenReturn(outstandingBalanceDto);
        when(loanRequestRepository.save(org.mockito.ArgumentMatchers.any(LoanRequestModel.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(commonUtil.getLoanResponseBodyDto(org.mockito.ArgumentMatchers.any(LoanRequestModel.class), org.mockito.ArgumentMatchers.eq(false)))
                .thenReturn(loanResponseBodyDto);
        when(loanRepaymentScheduleRepository.findByLoanId(reviewedLoanId)).thenReturn(List.of(repaymentScheduleModel));
        when(loanRepository.save(org.mockito.ArgumentMatchers.any(LoanModel.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(loanRestructuringRepository.save(org.mockito.ArgumentMatchers.any(LoanRestructuring.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            ResponseBodyWrapperDto<LoanResponseBodyDto> response = service.reviewLoanRestructuring(request, false);

            assertNotNull(response);
            assertNotNull(response.getData());
            assertNotNull(response.getData().getLoanMaturityDate());
        }
    }

    @Test
    void reviewLoanRestructuring_throwsBadRequestWhenApprovalStatusIsNull() {
        LoanCheckerRequestDto request = new LoanCheckerRequestDto();
        request.setRequestId(UUID.randomUUID());

        co.peerless.seabaas.client.user.UserProfileDto userProfileDto = buildReviewingUserProfile(true, Collections.emptyList());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(userProfileDto);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            LoanRestructuringException ex = assertThrows(
                    LoanRestructuringException.class,
                    () -> service.reviewLoanRestructuring(request, false)
            );

            assertEquals(HttpStatus.BAD_REQUEST, ex.getHttpStatus());
            assertEquals("Approval status cannot be null", ex.getMessage());
        }
    }


    @Test
    void retrieveLoanByLoanId_throwsWhenLoanNotFound() {
        UUID loanId = UUID.randomUUID();
        when(loanRepository.findByLoanId(loanId)).thenReturn(Optional.empty());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(null);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            LoanRestructuringException ex = assertThrows(
                    LoanRestructuringException.class,
                    () -> service.retrieveLoanByLoanId(loanId)
            );

            assertEquals(HttpStatus.BAD_REQUEST, ex.getHttpStatus());
            assertEquals("Loan with loan id: " + loanId + " does not exist", ex.getMessage());
        }
    }

    @Test
    void retrieveLoanByLoanId_throwsWhenLoanStatusIsNotDisbursedOrExpired() {
        UUID loanId = UUID.randomUUID();
        LoanModel loanModel = new LoanModel();
        loanModel.setLoanId(loanId);
        loanModel.setStatus(LoanStatus.PENDING_APPROVAL);
        when(loanRepository.findByLoanId(loanId)).thenReturn(Optional.of(loanModel));

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class)) {
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(null);
            commonUtilMock.when(CommonUtil::getCurrentUserToken).thenReturn("token");
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(org.mockito.Mockito.mock(HttpServletRequest.class));

            LoanRestructuringException ex = assertThrows(
                    LoanRestructuringException.class,
                    () -> service.retrieveLoanByLoanId(loanId)
            );

            assertEquals(HttpStatus.BAD_REQUEST, ex.getHttpStatus());
            assertEquals(
                    "Loan is neither disbursed nor expired and cannot be liquidated. Current loan status: " + LoanStatus.PENDING_APPROVAL,
                    ex.getMessage()
            );
        }
    }

    private LoanRestructureRequestDto buildValidRestructureRequest(UUID loanId) {
        LoanRestructureRequestDto request = new LoanRestructureRequestDto();
        request.setLoanId(loanId);
        request.setOutstandingBalance(new BigDecimal("1000"));
        request.setNewPrincipal(new BigDecimal("1000"));
        request.setInterestRate(new BigDecimal("12"));
        request.setTenorValue(6);
        request.setTenorPeriod(LoanTenorPeriod.MONTHS);
        request.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);
        request.setRepaymentPattern(LoanRepaymentPattern.REDUCING_BALANCE);
        request.setBulletType(BulletType.PRINCIPAL_REPAYMENT);
        request.setIsSlab(false);
        request.setGenerateAccount(false);
        return request;
    }

    private LoanCheckerRequestDto buildReviewRequest(UUID requestId, LoanActivityState approvalStatus) {
        LoanCheckerRequestDto request = new LoanCheckerRequestDto();
        request.setRequestId(requestId);
        request.setApprovalStatus(approvalStatus);
        request.setApproverComment("reviewed");
        return request;
    }

    private co.peerless.seabaas.client.user.UserProfileDto buildReviewingUserProfile(boolean isSuperUser, List<String> branchCodes) {
        co.peerless.seabaas.client.user.UserProfileDto userProfileDto =
                new co.peerless.seabaas.client.user.UserProfileDto();
        userProfileDto.setId(UUID.randomUUID());
        userProfileDto.setFirstname("Test");
        userProfileDto.setLastname("Reviewer");
        userProfileDto.setIs_superuser(isSuperUser);
        userProfileDto.setPermissions(List.of());
        userProfileDto.setBranch_code(branchCodes);
        return userProfileDto;
    }

    private LoanModel buildDisbursedLoan(UUID loanId, String loanAccount) {
        LoanModel loanModel = new LoanModel();
        loanModel.setLoanId(loanId);
        loanModel.setLoanAccount(loanAccount);
        loanModel.setStatus(LoanStatus.DISBURSED);
        loanModel.setCustomerNumber("CUST-001");
        loanModel.setAcctNo("0011223344");
        loanModel.setProductName("Product");
        loanModel.setPrincipal(new BigDecimal("1000"));
        loanModel.setDisburseAmount(new BigDecimal("1000"));
        return loanModel;
    }

    private LoanOutstandingBalanceDto buildOutstandingBalanceDto(UUID loanId) {
        LoanOutstandingBalanceDto dto = new LoanOutstandingBalanceDto();
        dto.setLoanRepaymentSchedule(List.of(buildRepaymentSchedule(loanId, LocalDate.now().plusWeeks(1))));
        dto.setBalPaidPerScheduleDtoList(Collections.emptyList());
        return dto;
    }

    private LoanRepaymentScheduleModel buildRepaymentSchedule(UUID loanId, LocalDate dueDate) {
        LoanRepaymentScheduleModel repaymentScheduleModel = new LoanRepaymentScheduleModel();
        repaymentScheduleModel.setId(UUID.randomUUID());
        repaymentScheduleModel.setLoanId(loanId);
        repaymentScheduleModel.setDueDate(dueDate);
        return repaymentScheduleModel;
    }

    private LoanResponseBodyDto buildLoanResponseBodyDto(UUID requestId, UUID loanId) {
        LoanResponseBodyDto loanResponseBodyDto = new LoanResponseBodyDto();
        loanResponseBodyDto.setRequestId(requestId);
        loanResponseBodyDto.setLoanId(loanId);
        loanResponseBodyDto.setLoanAccount("NEW-LOAN-ACCOUNT");
        loanResponseBodyDto.setProductName("Product");

        LoanResponseDto loanResponseDto = new LoanResponseDto();
        loanResponseDto.setLoanId(loanId);
        loanResponseDto.setPrincipal(new BigDecimal("1000"));
        loanResponseBodyDto.setLoan(loanResponseDto);
        return loanResponseBodyDto;
    }
}

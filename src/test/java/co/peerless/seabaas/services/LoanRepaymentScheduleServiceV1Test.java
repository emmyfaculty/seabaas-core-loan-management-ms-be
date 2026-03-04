package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.fiscalperiod.FiscalPeriodClient;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.SpringContext;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Answers.CALLS_REAL_METHODS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanRepaymentScheduleServiceV1Test {

    @Mock
    private LoanRepository loanRepository;
    @Mock
    private LoanRequestRepository loanRequestRepository;
    @Mock
    private LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    @Mock
    private SystemsAuditUtil systemsAuditUtil;
    @Mock
    private AuditLogPublisherService auditLogPublisherService;
    @Mock
    private RetrieveProductCreditFactoryDetails productDetails;
    @Mock
    private LoanTranchRepository loanTranchRepository;
    @Mock
    private LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    @Mock
    private CommonUtil commonUtil;
    @Mock
    private org.modelmapper.ModelMapper modelMapper;
    @Mock
    private FiscalPeriodClient fiscalPeriodClient;
    @Mock
    private FiscalPolicyService fiscalPolicyService;
    @Mock
    private CamsService camsService;
    @Mock
    private LoggerUtil log;

    @InjectMocks
    private LoanRepaymentScheduleServiceV1 service;

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private LoanRepaymentScheduleModel buildScheduleModel(UUID loanId, LocalDate dueDate,
                                                           LoanRepaymentStatus status,
                                                           BigDecimal interestAccrued) {
        LoanRepaymentScheduleModel model = new LoanRepaymentScheduleModel();
        model.setLoanId(loanId);
        model.setDueDate(dueDate);
        model.setPaymentStatus(status);
        model.setInterestAccrued(interestAccrued);
        return model;
    }

    private List<LoanRepaymentScheduleDto> executeBackdatedScheduleForPattern(LoanRepaymentPattern pattern, co.peerless.seabaas.enums.BulletType bulletType) {
        ReflectionTestUtils.setField(service, "log", log);
        ReflectionTestUtils.setField(service, "isFiscalPeriodEnabled", false);

        LocalDate businessDate = LocalDate.of(2026, 2, 12);
        LocalDate backdatedStart = LocalDate.of(2026, 1, 20);

        EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
        businessData.setDate(businessDate.toString());
        when(camsService.eocDate()).thenReturn(businessData);
        when(fiscalPolicyService.isBusinessDay(backdatedStart)).thenReturn(true);
        when(fiscalPolicyService.isWithinCurrentFiscalYear(backdatedStart)).thenReturn(true);

        ProductResponseDto product = new ProductResponseDto();
        ProductResponseDto.ProductDataDto productData = new ProductResponseDto.ProductDataDto();
        productData.setId(UUID.randomUUID());
        product.setResponseData(productData);
        when(productDetails.retrieveProductDetails(org.mockito.ArgumentMatchers.any())).thenReturn(product);

        LoanModel loan = new LoanModel();
        loan.setLoanId(UUID.randomUUID());
        loan.setProductId(UUID.randomUUID());
        loan.setLoanAccount("0001112223");
        loan.setCurrency("NGN");
        loan.setPrincipal(new BigDecimal("100000"));
        loan.setInterestRate(new BigDecimal("12"));
        loan.setRepaymentPattern(pattern);
        loan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);
        loan.setTenorValue(2);
        loan.setTenorPeriod(LoanTenorPeriod.MONTHS);
        loan.setLoanRequestType(LoanRequestType.BOOKING);
        loan.setIsMoratoriumReq(false);
        loan.setIsSlab(false);
        loan.setInterestValueScheduledDate(Timestamp.valueOf(backdatedStart.atStartOfDay()));
        loan.setInterestValueEffectiveDate(InterestValueEffectiveDateEnum.SCHEDULED_DATE);
        loan.setBookingDate(Timestamp.valueOf(businessDate.atStartOfDay()));
        loan.setCustomerNumber("CUST-1");
        loan.setAcctNo("0011223344");
        loan.setBulletType(bulletType);

        HttpServletRequest request = mock(HttpServletRequest.class);
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.randomUUID());
        user.setFirstname("Test");
        user.setLastname("User");
        user.setEmail("test@example.com");
        user.setTenant_id(UUID.randomUUID().toString());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class, CALLS_REAL_METHODS);
             MockedStatic<SpringContext> springContextMock = org.mockito.Mockito.mockStatic(SpringContext.class)) {
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(request);
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(user);
            commonUtilMock.when(() -> CommonUtil.getComputeDays(product))
                    .thenReturn(Map.of("year", 365, "computeType", "ACTUAL_365"));
            springContextMock.when(() -> SpringContext.getBean(LoggerUtil.class)).thenReturn(log);

            return service.generateLoanRepaymentSchedule(
                    loan, true, false, false, false, BigDecimal.ZERO
            );
        }
    }

    /**
     * Runs the modification schedule generation.
     *
     * @param loanId                   the loan ID — must match what's in existingSchedules
     * @param moveAccrualsToNewSchedule whether to move NOT_DUE accruals to the first new entry
     * @param existingSchedules         the schedules already in the DB (PAID, DUE, NOT_DUE, etc.)
     */
    private List<LoanRepaymentScheduleDto> executeModificationSchedule(UUID loanId,
                                                                        boolean moveAccrualsToNewSchedule,
                                                                        List<LoanRepaymentScheduleModel> existingSchedules) {
        return executeModificationSchedule(loanId, true, moveAccrualsToNewSchedule, existingSchedules);
    }

    private List<LoanRepaymentScheduleDto> executeModificationSchedule(UUID loanId,
                                                                        boolean isLoanRequest,
                                                                        boolean moveAccrualsToNewSchedule,
                                                                        List<LoanRepaymentScheduleModel> existingSchedules) {
        ReflectionTestUtils.setField(service, "log", log);
        ReflectionTestUtils.setField(service, "isFiscalPeriodEnabled", false);

        LocalDate businessDate = LocalDate.of(2026, 2, 17);

        EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
        businessData.setDate(businessDate.toString());
        when(camsService.eocDate()).thenReturn(businessData);

        ProductResponseDto product = new ProductResponseDto();
        ProductResponseDto.ProductDataDto productData = new ProductResponseDto.ProductDataDto();
        productData.setId(UUID.randomUUID());
        product.setResponseData(productData);
        when(productDetails.retrieveProductDetails(any())).thenReturn(product);

        LoanModel loan = new LoanModel();
        loan.setLoanId(loanId);
        loan.setProductId(UUID.randomUUID());
        loan.setLoanAccount("0001112224");
        loan.setCurrency("NGN");
        loan.setPrincipal(new BigDecimal("1000000"));
        loan.setInterestRate(new BigDecimal("12"));
        loan.setRepaymentPattern(LoanRepaymentPattern.FIXED);
        loan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);
        loan.setTenorValue(3);
        loan.setTenorPeriod(LoanTenorPeriod.MONTHS);
        loan.setLoanRequestType(LoanRequestType.MODIFICATION);
        loan.setLoanMaturityDate(Timestamp.valueOf(LocalDate.of(2026, 5, 5).atStartOfDay()));
        // cycle anchor: 5th of each month
        loan.setRepaymentStartDate(LocalDate.of(2026, 1, 5));
        loan.setIsMoratoriumReq(false);
        loan.setIsSlab(false);
        loan.setCustomerNumber("CUST-2");
        loan.setAcctNo("0011223345");

        org.mockito.Mockito.lenient()
                .when(loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loanId))
                .thenReturn(existingSchedules);

        // ModelMapper returns a DTO preserving dueDate and paymentStatus from the model
        // lenient() because existingSchedules may be empty → modelMapper never called
        org.mockito.Mockito.lenient().when(modelMapper.map(any(LoanRepaymentScheduleModel.class), eq(LoanRepaymentScheduleDto.class)))
                .thenAnswer(invocation -> {
                    LoanRepaymentScheduleModel m = invocation.getArgument(0);
                    LoanRepaymentScheduleDto dto = new LoanRepaymentScheduleDto();
                    dto.setDueDate(m.getDueDate());
                    dto.setPaymentStatus(m.getPaymentStatus());
                    return dto;
                });

        HttpServletRequest request = mock(HttpServletRequest.class);
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.randomUUID());
        user.setFirstname("Test");
        user.setLastname("User");
        user.setEmail("test@example.com");
        user.setTenant_id(UUID.randomUUID().toString());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class, CALLS_REAL_METHODS);
             MockedStatic<SpringContext> springContextMock = org.mockito.Mockito.mockStatic(SpringContext.class)) {
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(request);
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(user);
            commonUtilMock.when(() -> CommonUtil.getComputeDays(product))
                    .thenReturn(Map.of("year", 365, "computeType", "ACTUAL_365"));
            springContextMock.when(() -> SpringContext.getBean(LoggerUtil.class)).thenReturn(log);

            return service.generateLoanRepaymentSchedule(
                    loan, isLoanRequest, true, false, moveAccrualsToNewSchedule, loan.getPrincipal()
            );
        }
    }

    private void executeWithMoratorium(MoratoriumDuration duration, int moratoriumValue, String moratoriumPeriod, LocalDate scheduledDate) {
        ReflectionTestUtils.setField(service, "log", log);
        ReflectionTestUtils.setField(service, "isFiscalPeriodEnabled", false);

        LocalDate businessDate = LocalDate.of(2026, 2, 12);

        EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
        businessData.setDate(businessDate.toString());
        when(camsService.eocDate()).thenReturn(businessData);
        when(fiscalPolicyService.isBusinessDay(scheduledDate)).thenReturn(true);
        when(fiscalPolicyService.isWithinCurrentFiscalYear(scheduledDate)).thenReturn(true);

        ProductResponseDto product = new ProductResponseDto();
        ProductResponseDto.ProductDataDto productData = new ProductResponseDto.ProductDataDto();
        productData.setId(UUID.randomUUID());
        product.setResponseData(productData);
        org.mockito.Mockito.lenient().when(productDetails.retrieveProductDetails(org.mockito.ArgumentMatchers.any())).thenReturn(product);

        LoanModel loan = new LoanModel();
        loan.setLoanId(UUID.randomUUID());
        loan.setProductId(UUID.randomUUID());
        loan.setLoanAccount("0001112223");
        loan.setCurrency("NGN");
        loan.setPrincipal(new BigDecimal("100000"));
        loan.setInterestRate(new BigDecimal("12"));
        loan.setRepaymentPattern(LoanRepaymentPattern.FIXED);
        loan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);
        loan.setTenorValue(2);
        loan.setTenorPeriod(LoanTenorPeriod.MONTHS);
        loan.setLoanRequestType(LoanRequestType.BOOKING);
        loan.setIsMoratoriumReq(true);
        loan.setMoratoriumValue(moratoriumValue);
        loan.setMoratoriumPeriod(moratoriumPeriod);
        loan.setMoratoriumDuration(duration);
        loan.setIsSlab(false);
        loan.setInterestValueScheduledDate(Timestamp.valueOf(scheduledDate.atStartOfDay()));
        loan.setInterestValueEffectiveDate(InterestValueEffectiveDateEnum.SCHEDULED_DATE);
        loan.setBookingDate(Timestamp.valueOf(businessDate.atStartOfDay()));
        loan.setCustomerNumber("CUST-1");
        loan.setAcctNo("0011223344");

        HttpServletRequest request = mock(HttpServletRequest.class);
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.randomUUID());
        user.setFirstname("Test");
        user.setLastname("User");
        user.setEmail("test@example.com");
        user.setTenant_id(UUID.randomUUID().toString());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class, CALLS_REAL_METHODS);
             MockedStatic<SpringContext> springContextMock = org.mockito.Mockito.mockStatic(SpringContext.class)) {
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(request);
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(user);
            commonUtilMock.when(() -> CommonUtil.getComputeDays(product))
                    .thenReturn(Map.of("year", 365, "computeType", "ACTUAL_365"));
            springContextMock.when(() -> SpringContext.getBean(LoggerUtil.class)).thenReturn(log);

            service.generateLoanRepaymentSchedule(loan, true, false, false, false, BigDecimal.ZERO);
        }
    }

    // -------------------------------------------------------------------------
    // Backdated interest date tests
    // -------------------------------------------------------------------------

    @Test
    void backdatedInterestDate_extendsOnlyFirstSchedule_andKeepsTenorEndDateAnchoredToBusinessDate() {
        List<LoanRepaymentScheduleDto> schedule = executeBackdatedScheduleForPattern(LoanRepaymentPattern.FIXED, null);

        assertEquals(2, schedule.size());
        LoanRepaymentScheduleDto first = schedule.get(0);
        LoanRepaymentScheduleDto second = schedule.get(1);

        assertEquals(LocalDate.of(2026, 1, 20), first.getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 3, 12), first.getDueDate());
        assertEquals(51, first.getPeriodsInDay());

        assertEquals(LocalDate.of(2026, 3, 12), second.getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 4, 12), second.getDueDate());
        assertEquals(31, second.getPeriodsInDay());
    }

    @Test
    void backdatedInterestDate_appliesFirstPeriodOnly_forReducingBalance() {
        List<LoanRepaymentScheduleDto> schedule = executeBackdatedScheduleForPattern(LoanRepaymentPattern.REDUCING_BALANCE, null);

        assertEquals(2, schedule.size());
        assertEquals(LocalDate.of(2026, 1, 20), schedule.get(0).getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 3, 12), schedule.get(0).getDueDate());
        assertEquals(51, schedule.get(0).getPeriodsInDay());

        assertEquals(LocalDate.of(2026, 3, 12), schedule.get(1).getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 4, 12), schedule.get(1).getDueDate());
        assertEquals(31, schedule.get(1).getPeriodsInDay());
    }

    @Test
    void backdatedInterestDate_appliesFirstPeriodOnly_forEqualPrincipal() {
        List<LoanRepaymentScheduleDto> schedule = executeBackdatedScheduleForPattern(LoanRepaymentPattern.EQUAL_PRINCIPAL, null);

        assertEquals(2, schedule.size());
        assertEquals(LocalDate.of(2026, 1, 20), schedule.get(0).getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 3, 12), schedule.get(0).getDueDate());
        assertEquals(51, schedule.get(0).getPeriodsInDay());

        assertEquals(LocalDate.of(2026, 3, 12), schedule.get(1).getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 4, 12), schedule.get(1).getDueDate());
        assertEquals(31, schedule.get(1).getPeriodsInDay());
    }

    @Test
    void backdatedInterestDate_appliesFirstPeriodOnly_forBulletRepayment() {
        List<LoanRepaymentScheduleDto> schedule = executeBackdatedScheduleForPattern(
                LoanRepaymentPattern.BULLET, co.peerless.seabaas.enums.BulletType.PRINCIPAL_REPAYMENT
        );

        assertEquals(2, schedule.size());
        assertEquals(LocalDate.of(2026, 1, 20), schedule.get(0).getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 3, 12), schedule.get(0).getDueDate());

        assertEquals(LocalDate.of(2026, 3, 12), schedule.get(1).getScheduleStartDate());
        assertEquals(LocalDate.of(2026, 4, 12), schedule.get(1).getDueDate());
    }

    // -------------------------------------------------------------------------
    // Moratorium validation tests
    // -------------------------------------------------------------------------

    @Test
    void moratoriumIncludedInTenor_throwsWhenBackdatedGapLessThanMoratoriumDays() {
        // businessDate=2026-02-12, scheduledDate=2026-02-01 => backdated by 11 days, moratorium=1 MONTHS=30 days => should throw
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                executeWithMoratorium(MoratoriumDuration.INCLUDED_IN_LOAN, 1, "MONTHS", LocalDate.of(2026, 2, 1))
        );
        assertEquals("The backdated loan effective date must be earlier than the current business date by at least the moratorium period selected. Please adjust your backdated effective date or moratorium period.", ex.getMessage());
    }

    @Test
    void moratoriumNotIncludedInTenor_doesNotThrowWhenBackdated() {
        // businessDate=2026-02-12, scheduledDate=2026-02-01 => backdated by 11 days, moratorium=1 MONTHS=30 days
        // BUT NOT_INCLUDED_IN_LOAN => validation should be skipped, no exception
        assertDoesNotThrow(() ->
                executeWithMoratorium(MoratoriumDuration.NOT_INCLUDED_IN_LOAN, 1, "MONTHS", LocalDate.of(2026, 2, 1))
        );
    }

    @Test
    void moratoriumIncludedInTenor_throwsWhenEffectiveDateIsWellInThePast() {
        // businessDate=2026-02-12, scheduledDate=2026-01-20 => backdated by 23 days, moratorium=1 MONTHS=30 days => should throw
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                executeWithMoratorium(MoratoriumDuration.INCLUDED_IN_LOAN, 1, "MONTHS", LocalDate.of(2026, 1, 20))
        );
        assertEquals("The backdated loan effective date must be earlier than the current business date by at least the moratorium period selected. Please adjust your backdated effective date or moratorium period.", ex.getMessage());
    }

    @Test
    void moratoriumIncludedInTenor_doesNotThrowWhenBackdatedGapSufficient() {
        // businessDate=2026-02-12, scheduledDate=2026-01-01 => backdated by 42 days, moratorium=1 MONTHS=30 days => should pass
        assertDoesNotThrow(() ->
                executeWithMoratorium(MoratoriumDuration.INCLUDED_IN_LOAN, 1, "MONTHS", LocalDate.of(2026, 1, 1))
        );
    }

    @Test
    void moratoriumIncludedInTenor_doesNotThrowWhenEffectiveDateIsFuture() {
        // businessDate=2026-02-12, scheduledDate=2026-03-20 => future date, validation should be skipped
        assertDoesNotThrow(() ->
                executeWithMoratorium(MoratoriumDuration.INCLUDED_IN_LOAN, 1, "MONTHS", LocalDate.of(2026, 3, 20))
        );
    }

    // -------------------------------------------------------------------------
    // Modification flow tests
    // -------------------------------------------------------------------------

    @Test
    void modification_combinedResponseContainsKeptSchedulesPlusNewEntries() {
        // Business date: 2026-02-17, cycle anchor: 2026-01-05 (monthly)
        // Existing: PAID(2026-02-05), DUE(2026-03-05), NOT_DUE(2026-04-05)
        // Expected kept: PAID + DUE; new entries replace NOT_DUE period
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 2, 5), LoanRepaymentStatus.PAID, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("200"))
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, true, existing);

        // At least PAID + DUE kept, plus at least one new generated entry
        assertTrue(result.size() >= 3);

        // First entry is the earliest kept schedule (PAID)
        assertEquals(LocalDate.of(2026, 2, 5), result.get(0).getDueDate());
        assertEquals(LoanRepaymentStatus.PAID, result.get(0).getPaymentStatus());

        // Second entry is the DUE schedule
        assertEquals(LocalDate.of(2026, 3, 5), result.get(1).getDueDate());
        assertEquals(LoanRepaymentStatus.DUE, result.get(1).getPaymentStatus());

        // Verify that the original DB NOT_DUE model (2026-04-05, paymentStatus=NOT_DUE from existing)
        // is NOT kept verbatim — the kept set only includes PAID and DUE entries
        long keptCount = result.stream()
                .filter(d -> LoanRepaymentStatus.PAID.equals(d.getPaymentStatus())
                        || LoanRepaymentStatus.DUE.equals(d.getPaymentStatus()))
                .count();
        assertEquals(2, keptCount, "Only PAID and DUE entries should be kept from the DB");
    }

    @Test
    void modification_overlappingDueDateIsNotDuplicated() {
        // The existing DUE schedule has dueDate=2026-03-05.
        // The generated schedule also starts at 2026-03-05 (next cycle from business date 2026-02-17).
        // That entry must be filtered from newEntries so it does not appear twice.
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null)
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, true, existing);

        long countOfMarch5 = result.stream()
                .filter(d -> LocalDate.of(2026, 3, 5).equals(d.getDueDate()))
                .count();
        assertEquals(1, countOfMarch5, "2026-03-05 should appear exactly once — from the kept DUE schedule");
    }

    @Test
    void modification_movesNotDueAccrualsToFirstNewEntry() {
        // NOT_DUE schedule has interestAccrued=500; moveAccruals=true
        // The first generated new entry (not overlapping with DUE dates) must carry that accrual
        UUID loanId = UUID.randomUUID();
        BigDecimal notDueAccrual = new BigDecimal("500.00");
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, notDueAccrual)
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, true, existing);

        List<LoanRepaymentScheduleDto> newEntries = result.stream()
                .filter(d -> LoanRepaymentStatus.NOT_DUE.equals(d.getLoanStatus()))
                .toList();
        assertFalse(newEntries.isEmpty(), "Expected at least one newly generated NOT_DUE entry");
        assertEquals(notDueAccrual, newEntries.get(0).getAccuredInterest(),
                "Accruals from NOT_DUE schedules must be moved to the first new entry");
    }

    @Test
    void modification_setsZeroAccruedInterestWhenFlagIsFalse() {
        // NOT_DUE schedule has interestAccrued=300; moveAccruals=false
        // First new entry must have accuredInterest=ZERO, not null
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("300"))
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, false, false, existing);

        List<LoanRepaymentScheduleDto> newEntries = result.stream()
                .filter(d -> LoanRepaymentStatus.NOT_DUE.equals(d.getLoanStatus()))
                .toList();
        assertFalse(newEntries.isEmpty(), "Expected at least one newly generated NOT_DUE entry");
        assertEquals(BigDecimal.ZERO, newEntries.get(0).getAccuredInterest(),
                "accuredInterest must be ZERO (not null) when moveAccrualsToNewSchedule=false");
    }

    @Test
    void modification_keptSchedulesHaveAccruedInterestMappedFromModel() {
        // Existing DUE schedule has interestAccrued=150 stored in DB.
        // The kept DTO must expose that value via setAccuredInterest.
        UUID loanId = UUID.randomUUID();
        BigDecimal dueAccrual = new BigDecimal("150.00");
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, dueAccrual),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("300"))
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, true, existing);

        LoanRepaymentScheduleDto dueEntry = result.stream()
                .filter(d -> LoanRepaymentStatus.DUE.equals(d.getPaymentStatus()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("DUE entry not found in result"));
        assertEquals(dueAccrual, dueEntry.getAccuredInterest(),
                "Kept DUE schedule must have its interestAccrued exposed as accuredInterest");
    }

    /** Builds a valid modification loan; individual tests may override specific fields. */
    private LoanModel buildMinimalModificationLoan(UUID loanId) {
        LoanModel loan = new LoanModel();
        loan.setLoanId(loanId);
        loan.setProductId(UUID.randomUUID());
        loan.setLoanAccount("0009998887");
        loan.setCurrency("NGN");
        loan.setPrincipal(new BigDecimal("500000"));
        loan.setInterestRate(new BigDecimal("10"));
        loan.setRepaymentPattern(LoanRepaymentPattern.FIXED);
        loan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);
        loan.setTenorValue(3);
        loan.setTenorPeriod(LoanTenorPeriod.MONTHS);
        loan.setLoanRequestType(LoanRequestType.MODIFICATION);
        loan.setLoanMaturityDate(Timestamp.valueOf(LocalDate.of(2026, 5, 5).atStartOfDay()));
        loan.setRepaymentStartDate(LocalDate.of(2026, 1, 5));
        loan.setIsMoratoriumReq(false);
        loan.setIsSlab(false);
        loan.setCustomerNumber("CUST-3");
        loan.setAcctNo("0099887766");
        return loan;
    }

    /**
     * Runs modification schedule generation with a pre-built loan model.
     * Useful for validation-throw tests where the loan has an invalid configuration.
     */
    private void executeModificationWithLoan(LoanModel loan, List<LoanRepaymentScheduleModel> existingSchedules) {
        ReflectionTestUtils.setField(service, "log", log);
        ReflectionTestUtils.setField(service, "isFiscalPeriodEnabled", false);

        EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
        businessData.setDate("2026-02-17");
        when(camsService.eocDate()).thenReturn(businessData);

        ProductResponseDto product = new ProductResponseDto();
        ProductResponseDto.ProductDataDto productData = new ProductResponseDto.ProductDataDto();
        productData.setId(UUID.randomUUID());
        product.setResponseData(productData);
        org.mockito.Mockito.lenient().when(productDetails.retrieveProductDetails(any())).thenReturn(product);
        org.mockito.Mockito.lenient()
                .when(loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loan.getLoanId()))
                .thenReturn(existingSchedules);
        org.mockito.Mockito.lenient()
                .when(modelMapper.map(any(LoanRepaymentScheduleModel.class), eq(LoanRepaymentScheduleDto.class)))
                .thenAnswer(invocation -> {
                    LoanRepaymentScheduleModel m = invocation.getArgument(0);
                    LoanRepaymentScheduleDto dto = new LoanRepaymentScheduleDto();
                    dto.setDueDate(m.getDueDate());
                    dto.setPaymentStatus(m.getPaymentStatus());
                    return dto;
                });

        HttpServletRequest request = mock(HttpServletRequest.class);
        UserProfileDto user = new UserProfileDto();
        user.setId(UUID.randomUUID());
        user.setFirstname("Test");
        user.setLastname("User");
        user.setEmail("test@example.com");
        user.setTenant_id(UUID.randomUUID().toString());

        try (MockedStatic<CommonUtil> commonUtilMock = org.mockito.Mockito.mockStatic(CommonUtil.class, CALLS_REAL_METHODS);
             MockedStatic<SpringContext> springContextMock = org.mockito.Mockito.mockStatic(SpringContext.class)) {
            commonUtilMock.when(CommonUtil::getCurrentHttpServletRequest).thenReturn(request);
            commonUtilMock.when(CommonUtil::getCurrentUserProfile).thenReturn(user);
            commonUtilMock.when(() -> CommonUtil.getComputeDays(product))
                    .thenReturn(Map.of("year", 365, "computeType", "ACTUAL_365"));
            springContextMock.when(() -> SpringContext.getBean(LoggerUtil.class)).thenReturn(log);

            service.generateLoanRepaymentSchedule(
                    loan, true, true, false, false, loan.getPrincipal()
            );
        }
    }

    @Test
    void modification_sumOfMultipleNotDueAccrualsMovedToFirstNewEntry() {
        // Two NOT_DUE schedules with accruals 200 + 350 = 550 total; moveAccruals=true
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("200")),
                buildScheduleModel(loanId, LocalDate.of(2026, 5, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("350"))
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, true, existing);

        List<LoanRepaymentScheduleDto> newEntries = result.stream()
                .filter(d -> LoanRepaymentStatus.NOT_DUE.equals(d.getLoanStatus()))
                .toList();
        assertFalse(newEntries.isEmpty(), "Expected newly generated NOT_DUE entries");
        assertEquals(new BigDecimal("550"), newEntries.get(0).getAccuredInterest(),
                "Sum of all NOT_DUE accruals (200+350=550) must be moved to the first new entry");
    }

    // -------------------------------------------------------------------------
    // Modification validation / guard regression tests
    // -------------------------------------------------------------------------

    @Test
    void modification_throwsWhenMoratoriumIsActive() {
        UUID loanId = UUID.randomUUID();
        LoanModel loan = buildMinimalModificationLoan(loanId);
        loan.setIsMoratoriumReq(true);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> executeModificationWithLoan(loan, List.of()));
        assertEquals("Loan modification during active moratorium period is not supported", ex.getMessage());
    }

    @Test
    void modification_throwsWhenSlabScheduleIsUsed() {
        UUID loanId = UUID.randomUUID();
        LoanModel loan = buildMinimalModificationLoan(loanId);
        loan.setIsSlab(true);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> executeModificationWithLoan(loan, List.of()));
        assertTrue(ex.getMessage().contains("custom slab-based schedules"),
                "Should reject slab-based loan modification");
    }

    @Test
    void modification_throwsWhenCustomRepaymentFrequency() {
        UUID loanId = UUID.randomUUID();
        LoanModel loan = buildMinimalModificationLoan(loanId);
        loan.setRepaymentFrequency(LoanRepaymentFrequency.CUSTOM);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> executeModificationWithLoan(loan, List.of()));
        assertTrue(ex.getMessage().contains("CUSTOM repayment frequency"),
                "Should reject CUSTOM frequency loan modification");
    }

    @Test
    void modification_throwsWhenNoCycleAnchorAvailable() {
        UUID loanId = UUID.randomUUID();
        LoanModel loan = buildMinimalModificationLoan(loanId);
        loan.setRepaymentStartDate(null); // no cycle anchor, no fallback dates

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> executeModificationWithLoan(loan, List.of()));
        assertEquals(
                "Repayment start date, interest value scheduled date, or disburse date is required.",
                ex.getMessage()
        );
    }

    @Test
    void modification_partiallyPaidScheduleIsKeptNotReplaced() {
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 2, 5), LoanRepaymentStatus.PARTIALLY_PAID, new BigDecimal("50")),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("100"))
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, true, existing);

        long partiallyPaidCount = result.stream()
                .filter(d -> LoanRepaymentStatus.PARTIALLY_PAID.equals(d.getPaymentStatus()))
                .count();
        assertEquals(1, partiallyPaidCount, "PARTIALLY_PAID schedule must be kept in the result");
    }

    @Test
    void modification_withNoExistingSchedulesReturnsOnlyNewEntries() {
        UUID loanId = UUID.randomUUID();

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, false, List.of());

        assertFalse(result.isEmpty(), "Should return newly generated schedule entries");
        assertTrue(result.stream().allMatch(d -> LoanRepaymentStatus.NOT_DUE.equals(d.getLoanStatus())),
                "All entries should be NOT_DUE when no existing schedules");
    }

    @Test
    void modification_nullAccruedInterestOnNotDueTreatedAsZero() {
        // NOT_DUE has interestAccrued=null; should not NPE and accrual sum should be 0
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, null) // null accrual
        );

        List<LoanRepaymentScheduleDto> result = assertDoesNotThrow(
                () -> executeModificationSchedule(loanId, true, existing),
                "Null interestAccrued on NOT_DUE must not throw NPE"
        );

        List<LoanRepaymentScheduleDto> newEntries = result.stream()
                .filter(d -> LoanRepaymentStatus.NOT_DUE.equals(d.getLoanStatus()))
                .toList();
        assertFalse(newEntries.isEmpty());
        assertEquals(BigDecimal.ZERO, newEntries.get(0).getAccuredInterest(),
                "Null accruals should be treated as ZERO, resulting in ZERO total");
    }

    @Test
    void modification_previewDoesNotWriteToDatabase() {
        // isLoanRequest=true (preview) — deleteByLoanId, deleteNotDueByLoanId, saveAll must NEVER be called
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("200"))
        );

        executeModificationSchedule(loanId, true, existing);

        verify(loanRepaymentScheduleRepository, never()).deleteByLoanId(any());
        verify(loanRepaymentScheduleRepository, never()).deleteNotDueByLoanId(any());
        verify(loanRepaymentScheduleRepository, never()).saveAll(any());
    }

    @Test
    void nonModification_doesNotTriggerModificationLogic() {
        // isLoanModification=false — must not call findByLoanIdOrderByDueDateAsc (modification-only path)
        List<LoanRepaymentScheduleDto> schedule =
                executeBackdatedScheduleForPattern(LoanRepaymentPattern.FIXED, null);

        assertFalse(schedule.isEmpty());
        verify(loanRepaymentScheduleRepository, never()).findByLoanIdOrderByDueDateAsc(any());
    }

    @Test
    void modification_keptSchedulesAreSortedBeforeNewEntries() {
        // keptDtos (ordered by dueDate from DB query) must appear before newEntries in combined list
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 1, 5), LoanRepaymentStatus.PAID, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 2, 5), LoanRepaymentStatus.PAID, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("75"))
        );

        List<LoanRepaymentScheduleDto> result = executeModificationSchedule(loanId, true, existing);

        // First 3 must be the kept schedules (PAID, PAID, DUE) in due-date order
        assertEquals(LoanRepaymentStatus.PAID, result.get(0).getPaymentStatus());
        assertEquals(LocalDate.of(2026, 1, 5), result.get(0).getDueDate());
        assertEquals(LoanRepaymentStatus.PAID, result.get(1).getPaymentStatus());
        assertEquals(LocalDate.of(2026, 2, 5), result.get(1).getDueDate());
        assertEquals(LoanRepaymentStatus.DUE, result.get(2).getPaymentStatus());
        assertEquals(LocalDate.of(2026, 3, 5), result.get(2).getDueDate());
        // Remaining entries are newly generated NOT_DUE
        assertTrue(result.size() > 3);
        assertTrue(result.subList(3, result.size()).stream()
                .allMatch(d -> LoanRepaymentStatus.NOT_DUE.equals(d.getLoanStatus())));
    }

    @Test
    void modification_persistsWhenNotPreview() {
        // isLoanRequest=false (actual modification, not preview):
        // - with moveAccrualsToNewSchedule=false, fallback persistence path is used
        // - deleteByLoanId must be called
        // - deleteNotDueByLoanId must NOT be called
        // - saveAll must be called
        UUID loanId = UUID.randomUUID();
        List<LoanRepaymentScheduleModel> existing = List.of(
                buildScheduleModel(loanId, LocalDate.of(2026, 3, 5), LoanRepaymentStatus.DUE, null),
                buildScheduleModel(loanId, LocalDate.of(2026, 4, 5), LoanRepaymentStatus.NOT_DUE, new BigDecimal("100"))
        );

        executeModificationSchedule(loanId, false, false, existing);

        verify(loanRepaymentScheduleRepository).deleteByLoanId(loanId);
        verify(loanRepaymentScheduleRepository, never()).deleteNotDueByLoanId(any());
        verify(loanRepaymentScheduleRepository).saveAll(any());
    }
}

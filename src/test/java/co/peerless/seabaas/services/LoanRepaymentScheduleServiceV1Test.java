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
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.model.lms.LoanModel;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Answers.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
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
        loan.setIsMoratoriumReq(false);
        loan.setIsSlab(false);
        loan.setInterestValueScheduledDate(Timestamp.valueOf(backdatedStart.atStartOfDay()));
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
}

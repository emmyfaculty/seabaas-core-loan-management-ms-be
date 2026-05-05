package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.PricingConfiguration;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.repository.lms.InterestRateHistoryRepository;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.repository.lms.ProductRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanRepaymentScheduleServiceTest {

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
    private ModelMapper modelMapper;
    @Mock
    private CommonUtil commonUtil;
    @Mock
    private InterestRateHistoryRepository interestRateHistoryRepository;
    @Mock
    private RetrieveProductCreditFactoryDetails retrieveProductCreditFactoryDetails;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private LoanActivityRepository loanActivityRepository;
    @Mock
    private CamsService camsService;

    @InjectMocks
    private LoanRepaymentScheduleService service;

    @Test
    void processRepaymentSchedule_usesBusinessDateForSelectionAndFirstPeriodUpdate() {
        UUID loanId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        LocalDate businessDate = today.plusDays(1);
        LocalDate dueDate = today.plusDays(11);

        LoanModel loan = new LoanModel();
        loan.setLoanId(loanId);
        loan.setLoanAccount("LN-001");
        loan.setProductId(productId);
        loan.setPrincipal(new BigDecimal("1000.00"));
        loan.setRepaymentPattern(LoanRepaymentPattern.FIXED);
        loan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);

        LoanRepaymentScheduleModel existingSchedule = new LoanRepaymentScheduleModel();
        existingSchedule.setId(UUID.randomUUID());
        existingSchedule.setLoanId(loanId);
        existingSchedule.setDueDate(dueDate);
        existingSchedule.setPrincipal(new BigDecimal("1000.00"));
        existingSchedule.setInterest(new BigDecimal("300.00"));
        existingSchedule.setPeriodsInDay(30);
        existingSchedule.setOpeningPrincipalBalance(new BigDecimal("1000.00"));
        existingSchedule.setOutstandingPrincipalBalance(new BigDecimal("1000.00"));
        existingSchedule.setCreatedBy("tester");
        existingSchedule.setCreatedById(UUID.randomUUID());
        existingSchedule.setDateCreated(LocalDateTime.now().minusDays(1));

        EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
        businessData.setDate(businessDate.toString());

        ProductResponseDto product = new ProductResponseDto();
        ProductResponseDto.ProductDataDto productData = new ProductResponseDto.ProductDataDto();
        productData.setId(productId);
        PricingConfiguration pricingConfiguration = new PricingConfiguration();
        pricingConfiguration.setIntComputeDays("Actual/365");
        productData.setPricingConfiguration(pricingConfiguration);
        product.setResponseData(productData);

        when(camsService.eocDate()).thenReturn(businessData);
        lenient().when(productDetails.retrieveProductDetails(productId)).thenReturn(product);
        lenient().when(retrieveProductCreditFactoryDetails.retrieveProductDetails(productId)).thenReturn(product);
        when(loanRepaymentScheduleRepository.findUnpaidSchedulesByLoanIdPaged(
                eq(loanId), eq(businessDate), eq(PageRequest.of(0, 100))))
                .thenReturn(new PageImpl<>(List.of(existingSchedule), PageRequest.of(0, 100), 1));
        when(loanRepaymentScheduleRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ReflectionTestUtils.invokeMethod(
                service,
                "processRepaymentSchedule",
                loan,
                new BigDecimal("10"),
                new BigDecimal("20")
        );

        verify(loanRepaymentScheduleRepository).findUnpaidSchedulesByLoanIdPaged(
                eq(loanId), eq(businessDate), eq(PageRequest.of(0, 100)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LoanRepaymentScheduleModel>> savedSchedulesCaptor =
                ArgumentCaptor.forClass((Class) List.class);
        verify(loanRepaymentScheduleRepository, times(2)).saveAll(savedSchedulesCaptor.capture());

        List<LoanRepaymentScheduleModel> replacementSchedules = savedSchedulesCaptor.getAllValues().get(1);
        LoanRepaymentScheduleModel replacementSchedule = replacementSchedules.get(0);

        assertEquals(new BigDecimal("5.48"), replacementSchedule.getInterest());
        assertEquals(new BigDecimal("1005.48"), replacementSchedule.getTotalAmount());
        assertEquals(10, replacementSchedule.getPeriodsInDay());
    }

    @Test
    void processRepaymentSchedule_rebuildsReducingBalanceSchedulesUsingEmiPattern() {
        UUID loanId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        LocalDate businessDate = today.plusDays(1);

        LoanModel loan = new LoanModel();
        loan.setLoanId(loanId);
        loan.setLoanAccount("LN-RB");
        loan.setProductId(productId);
        loan.setPrincipal(new BigDecimal("1000.00"));
        loan.setRepaymentPattern(LoanRepaymentPattern.REDUCING_BALANCE);
        loan.setRepaymentFrequency(LoanRepaymentFrequency.MONTHLY);

        LoanRepaymentScheduleModel firstSchedule = new LoanRepaymentScheduleModel();
        firstSchedule.setId(UUID.randomUUID());
        firstSchedule.setLoanId(loanId);
        firstSchedule.setDueDate(today.plusDays(11));
        firstSchedule.setPrincipal(new BigDecimal("500.00"));
        firstSchedule.setInterest(new BigDecimal("50.00"));
        firstSchedule.setPeriodsInDay(30);
        firstSchedule.setOpeningPrincipalBalance(new BigDecimal("1000.00"));
        firstSchedule.setOutstandingPrincipalBalance(new BigDecimal("1000.00"));
        firstSchedule.setCreatedBy("tester");
        firstSchedule.setCreatedById(UUID.randomUUID());
        firstSchedule.setDateCreated(LocalDateTime.now().minusDays(1));

        LoanRepaymentScheduleModel secondSchedule = new LoanRepaymentScheduleModel();
        secondSchedule.setId(UUID.randomUUID());
        secondSchedule.setLoanId(loanId);
        secondSchedule.setDueDate(today.plusDays(41));
        secondSchedule.setPrincipal(new BigDecimal("500.00"));
        secondSchedule.setInterest(new BigDecimal("40.00"));
        secondSchedule.setPeriodsInDay(30);
        secondSchedule.setOpeningPrincipalBalance(new BigDecimal("500.00"));
        secondSchedule.setOutstandingPrincipalBalance(new BigDecimal("500.00"));
        secondSchedule.setCreatedBy("tester");
        secondSchedule.setCreatedById(UUID.randomUUID());
        secondSchedule.setDateCreated(LocalDateTime.now().minusDays(1));

        EocDateChangeResponse.Value businessData = new EocDateChangeResponse.Value();
        businessData.setDate(businessDate.toString());

        ProductResponseDto product = new ProductResponseDto();
        ProductResponseDto.ProductDataDto productData = new ProductResponseDto.ProductDataDto();
        productData.setId(productId);
        PricingConfiguration pricingConfiguration = new PricingConfiguration();
        pricingConfiguration.setIntComputeDays("Actual/365");
        productData.setPricingConfiguration(pricingConfiguration);
        product.setResponseData(productData);

        when(camsService.eocDate()).thenReturn(businessData);
        lenient().when(productDetails.retrieveProductDetails(productId)).thenReturn(product);
        lenient().when(retrieveProductCreditFactoryDetails.retrieveProductDetails(productId)).thenReturn(product);
        when(loanRepaymentScheduleRepository.findUnpaidSchedulesByLoanIdPaged(
                eq(loanId), eq(businessDate), eq(PageRequest.of(0, 100))))
                .thenReturn(new PageImpl<>(List.of(firstSchedule, secondSchedule), PageRequest.of(0, 100), 2));
        when(loanRepaymentScheduleRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ReflectionTestUtils.invokeMethod(
                service,
                "processRepaymentSchedule",
                loan,
                new BigDecimal("10"),
                new BigDecimal("12")
        );

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LoanRepaymentScheduleModel>> savedSchedulesCaptor =
                ArgumentCaptor.forClass((Class) List.class);
        verify(loanRepaymentScheduleRepository, times(2)).saveAll(savedSchedulesCaptor.capture());

        List<LoanRepaymentScheduleModel> replacementSchedules = savedSchedulesCaptor.getAllValues().get(1);
        LoanRepaymentScheduleModel replacementFirst = replacementSchedules.get(0);
        LoanRepaymentScheduleModel replacementSecond = replacementSchedules.get(1);

        assertEquals(new BigDecimal("3.29"), replacementFirst.getInterest());
        assertEquals(new BigDecimal("504.22"), replacementFirst.getPrincipal());
        assertEquals(new BigDecimal("507.51"), replacementFirst.getTotalAmount());
        assertEquals(new BigDecimal("495.78"), replacementFirst.getOutstandingPrincipalBalance());
        assertEquals(10, replacementFirst.getPeriodsInDay());

        assertEquals(new BigDecimal("4.89"), replacementSecond.getInterest());
        assertEquals(new BigDecimal("495.78"), replacementSecond.getPrincipal());
        assertEquals(new BigDecimal("500.67"), replacementSecond.getTotalAmount());
        assertEquals(BigDecimal.ZERO.setScale(2), replacementSecond.getOutstandingPrincipalBalance());
    }
}

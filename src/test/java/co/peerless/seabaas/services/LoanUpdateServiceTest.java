//package co.peerless.seabaas.services;
//
//import co.peerless.seabaas.client.audit.AuditLogPublisherService;
//import co.peerless.seabaas.client.user.UserProfileDto;
//import co.peerless.seabaas.dto.request.BulkRequestReviewDto;
//import co.peerless.seabaas.dto.request.RequestReviewDto;
//import co.peerless.seabaas.dto.response.BatchStatusResponse;
//import co.peerless.seabaas.dto.response.BulkRequestReviewResponse;
//import co.peerless.seabaas.dto.response.LoanInterestRateDtoV2;
//import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
//import co.peerless.seabaas.enums.LoanRequestReview;
//import co.peerless.seabaas.enums.LoanTenorPeriod;
//import co.peerless.seabaas.exceptions.NotFoundException;
//import co.peerless.seabaas.model.lms.*;
//import co.peerless.seabaas.repository.lms.*;
//import co.peerless.seabaas.util.CommonUtil;
//import co.peerless.seabaas.util.ExcelProcessingUtil;
//import co.peerless.seabaas.util.LoggerUtil;
//import co.peerless.seabaas.util.SystemsAuditUtil;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Nested;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.extension.ExtendWith;
//import org.mockito.InjectMocks;
//import org.mockito.Mock;
//import org.mockito.MockedStatic;
//import org.mockito.junit.jupiter.MockitoExtension;
//import org.modelmapper.ModelMapper;
//import org.springframework.data.domain.Page;
//import org.springframework.data.domain.PageImpl;
//import org.springframework.data.domain.PageRequest;
//import org.springframework.test.util.ReflectionTestUtils;
//import org.springframework.web.multipart.MultipartFile;
//
//import java.math.BigDecimal;
//import java.sql.Timestamp;
//import java.util.List;
//import java.util.Optional;
//import java.util.UUID;
//
//import static org.junit.Assert.*;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.eq;
//import static org.mockito.Mockito.*;
//
//@ExtendWith(MockitoExtension.class)
//public class LoanUpdateServiceTest {
//    @InjectMocks
//    private LoanUpdateService loanUpdateService;
//
//    @Mock
//    private LoanRepository loanRepository;
//    @Mock private ProductRepository productRepository;
//    @Mock private ModelMapper modelMapper;
//    @Mock private CommonUtil commonUtil;
//    @Mock private SystemsAuditUtil systemsAuditUtil;
//    @Mock private LoanRequestRepository loanRequestRepository;
//    @Mock private LoanActivityRepository loanActivityRepository;
//    @Mock private AuditLogPublisherService auditLogPublisherService;
//    @Mock private LoanInterestUploadRepository loanInterestUploadRepository;
//    @Mock private LoanInterestBatchSummaryRepository loanInterestBatchSummaryRepository;
//    @Mock private CamsService camsService;
//    @Mock private LoggerUtil log;
//
//    private UserProfileDto mockUserProfile;
//    private String testBatchId;
//
//    @BeforeEach
//    void setUp() {
//        testBatchId = UUID.randomUUID().toString();
//
//        // Inject the mock LoggerUtil via reflection since it's field-injected with @Autowired
////        ReflectionTestUtils.setField(loanUpdateService, "log", log);
//
//        mockUserProfile = new UserProfileDto();
//        mockUserProfile.setId(UUID.randomUUID());
//        mockUserProfile.setFirstname("Test");
//        mockUserProfile.setLastname("User");
//        mockUserProfile.setBranch("Main Branch");
//        mockUserProfile.setTenant_id(UUID.randomUUID().toString());
//        mockUserProfile.setIs_superuser(false);
//    }
//
//
//    @Test
//    public void getBatchStatus_shouldReturnBatchStatus() {
//        String batchId = "batch-1";
//
//        LoanInterestBatchSummaryModel batch = new LoanInterestBatchSummaryModel();
//        batch.setBatchId(batchId);
//        batch.setTotalCount(10);
//        batch.setValidCount(7);
//        batch.setInvalidCount(3);
//        batch.setStatus("PROCESSING");
//
//        when(loanInterestBatchSummaryRepository.findByBatchId(batchId))
//                .thenReturn(Optional.of(batch));
//
//        ResponseBodyWrapperDto<BatchStatusResponse> response =
//                loanUpdateService.getBatchStatus(batchId);
//
//        assertNotNull(response);
//        assertEquals("0", response.getStatus().getStatusCode());
//
//        BatchStatusResponse data = response.getData();
//        assertEquals(batchId, data.getBatchId());
//        assertEquals(10, data.getTotalRecords());
//        assertEquals(7, data.getValidRecords());
//        assertEquals(3, data.getInvalidRecords());
//    }
//
//
//    @Test
//    public void getBatchStatus_shouldThrow_whenBatchNotFound() {
//        String batchId = "invalid";
//
//        when(loanInterestBatchSummaryRepository.findByBatchId(batchId))
//                .thenReturn(Optional.empty());
//
//        assertThrows(RuntimeException.class,
//                () -> loanUpdateService.getBatchStatus(batchId));
//    }
//
//
//    @Test
//    public void getBatchRecords_shouldReturnPagedRecords() {
//        String batchId = "batch-1";
//
//        List<LoanInterestUploadModel> list = List.of(new LoanInterestUploadModel());
//        Page<LoanInterestUploadModel> page =
//                new PageImpl<>(list);
//
//        when(loanInterestUploadRepository.findByBatchId(eq(batchId), any()))
//                .thenReturn(page);
//
//        ResponseBodyWrapperDto<Page<LoanInterestUploadModel>> response =
//                loanUpdateService.getBatchRecords(batchId, 0, 10, "dateCreated", "DESC");
//
//        assertNotNull(response);
//        assertEquals(1, response.getData().getContent().size());
//
//        verify(loanInterestUploadRepository)
//                .findByBatchId(eq(batchId), any(PageRequest.class));
//    }
//
//
//    @Test
//    public void reviewBulkInterestRate_shouldApproveRequests() {
//
//        BulkRequestReviewDto bulkDto = new BulkRequestReviewDto();
//
//        RequestReviewDto review = new RequestReviewDto();
//        review.setRequestId(UUID.randomUUID());
//        review.setApprovalStatus(LoanRequestReview.APPROVED);
//
//        bulkDto.setReviews(List.of(review));
//
//        LoanRequestModel requestModel = new LoanRequestModel();
//        requestModel.setLoanAccount("123");
//        requestModel.setInterestRate(BigDecimal.TEN);
//
//        LoanModel loan = new LoanModel();
//        loan.setLoanAccount("123");
//
//        when(loanRequestRepository.findByRequestIdAndLoanRequestTypeAndStatus(
//                any(), any(), any()))
//                .thenReturn(Optional.of(requestModel));
//
//        when(loanRepository.findByLoanAccountNumber("123"))
//                .thenReturn(loan);
//
//        when(loanRequestRepository.findByRequestIdAndStatus(any(), any()))
//                .thenReturn(List.of(requestModel));
//
//        ResponseBodyWrapperDto<List<BulkRequestReviewResponse>> response =
//                loanUpdateService.reviewBulkInterestRate(bulkDto);
//
//        assertEquals(1, response.getData().size());
//
//        verify(loanRepository).save(any());
//        verify(loanRequestRepository, atLeastOnce()).save(any());
//    }
//
//
//    @Test
//    public void reviewBulkInterestRate_shouldRejectRequests() {
//
//        BulkRequestReviewDto bulkDto = new BulkRequestReviewDto();
//
//        RequestReviewDto review = new RequestReviewDto();
//        review.setRequestId(UUID.randomUUID());
//        review.setApprovalStatus(LoanRequestReview.REJECTED);
//
//        bulkDto.setReviews(List.of(review));
//
//        LoanRequestModel requestModel = new LoanRequestModel();
//        requestModel.setLoanAccount("123");
//
//        when(loanRequestRepository.findByRequestIdAndLoanRequestTypeAndStatus(
//                any(), any(), any()))
//                .thenReturn(Optional.of(requestModel));
//
//        when(loanRequestRepository.findByRequestIdAndStatus(any(), any()))
//                .thenReturn(List.of(requestModel));
//
//        ResponseBodyWrapperDto<List<BulkRequestReviewResponse>> response =
//                loanUpdateService.reviewBulkInterestRate(bulkDto);
//
//        assertEquals(1, response.getData().size());
//
//        verify(loanRepository, never()).save(any());
//    }
//
//    @Test
//    public void validateBulkLoanInterestRates_shouldProcessValidRows() throws Exception {
//
//        MultipartFile file = mock(MultipartFile.class);
//        String batchId = "batch-1";
//
//        LoanInterestRateDtoV2 dto = new LoanInterestRateDtoV2();
//        dto.setLoanAccount("123");
//        dto.setInterestRate(BigDecimal.TEN);
//        dto.setValid(true);
//
//        LoanModel loan = new LoanModel();
//        loan.setLoanAccount("123");
//        loan.setInterestRate(BigDecimal.ONE);
//        loan.setDisburseDate(new Timestamp(System.currentTimeMillis()));
//        loan.setTenorValue(12);
//        loan.setTenorPeriod(LoanTenorPeriod.MONTHS);
//
//        ProductModel product = new ProductModel();
//        product.setMaxInterestRate(BigDecimal.valueOf(20));
//
//        when(loanRepository.findByLoanAccountAndStatus(any(), any()))
//                .thenReturn(Optional.of(loan));
//
//        when(productRepository.findByIdAndIsActive(any()))
//                .thenReturn(Optional.of(product));
//
//        when(loanRequestRepository.save(any()))
//                .thenReturn(new LoanRequestModel());
//
//        try (MockedStatic<ExcelProcessingUtil> mocked =
//                     mockStatic(ExcelProcessingUtil.class)) {
//
//            mocked.when(() -> ExcelProcessingUtil.convertCSVRows(file))
//                    .thenReturn(List.of(dto));
//
//            loanUpdateService.validateBulkLoanInterestRates(file, batchId);
//
//            verify(loanInterestUploadRepository, atLeastOnce())
//                    .saveAndFlush(any());
//
//            verify(loanInterestBatchSummaryRepository)
//                    .save(any());
//        }
//    }
//
//
//    @Test
//    public void validateBulkLoanInterestRates_shouldHandleLoanNotFound() throws Exception {
//
//        MultipartFile file = mock(MultipartFile.class);
//        String batchId = "batch-1";
//
//        LoanInterestRateDtoV2 dto = new LoanInterestRateDtoV2();
//        dto.setLoanAccount("999");
//        dto.setValid(true);
//
//        when(loanRepository.findByLoanAccountAndStatus(any(), any()))
//                .thenThrow(new NotFoundException("not found"));
//
//        try (MockedStatic<ExcelProcessingUtil> mocked =
//                     mockStatic(ExcelProcessingUtil.class)) {
//
//            mocked.when(() -> ExcelProcessingUtil.convertCSVRows(file))
//                    .thenReturn(List.of(dto));
//
//            assertThrows(Exception.class, () ->
//                    loanUpdateService.validateBulkLoanInterestRates(file, batchId));
//        }
//    }
//}

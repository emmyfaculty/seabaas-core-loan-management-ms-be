package co.peerless.seabaas.services;

import co.peerless.seabaas.client.account.opening.AccountOpeningClient;
import co.peerless.seabaas.client.account.opening.AccountOpeningRequestDto;
import co.peerless.seabaas.client.account.opening.AccountOpeningResponseDto;
import co.peerless.seabaas.client.account.retriever.AccountRetrieverResponseDto;
import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.customer.management.CustomerProfileRetrieverService;
import co.peerless.seabaas.client.investment.InvestmentCashLockClient;
import co.peerless.seabaas.client.investment.InvestmentLockResponseDto;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.configs.PropConfigs;
import co.peerless.seabaas.dto.AccountingEntryDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.LoanDraftDto;
import co.peerless.seabaas.dto.LoanDto;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.LoanRepaymentDto;
import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import co.peerless.seabaas.dto.LoanTermsDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.request.ChargeRequestDto;
import co.peerless.seabaas.dto.request.CustomRepaymentDateRange;
import co.peerless.seabaas.dto.request.CustomRepaymentSummaryRequest;
import co.peerless.seabaas.dto.request.LoanCheckerRequestDto;
import co.peerless.seabaas.dto.request.LoanModificationRequest;
import co.peerless.seabaas.dto.request.LoanPenalInterestRateDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDraftDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperDto;
import co.peerless.seabaas.dto.request.RequestBodyWrapperLoanRoutingDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.request.UpdateLoanRelationshipOfficerRequestDto;
import co.peerless.seabaas.dto.request.WaiverRequest;
import co.peerless.seabaas.dto.request.WriteOffLoanRequestDto;
import co.peerless.seabaas.dto.response.CustomRepaymentSummaryResponse;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.ChargeResponseDto;
import co.peerless.seabaas.dto.response.LoanResponseBodyDto;
import co.peerless.seabaas.dto.response.LoanSuggestionDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.AccountEventEnum;
import co.peerless.seabaas.enums.DayCountConvention;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DocumentStatus;
import co.peerless.seabaas.enums.InterestManagementType;
import co.peerless.seabaas.enums.InterestRateTypeEnum;
import co.peerless.seabaas.enums.LiquidationStatus;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanBookingChannel;
import co.peerless.seabaas.enums.LoanFetchType;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRequestReview;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.LoanTypesEnum;
import co.peerless.seabaas.enums.NotificationEventType;
import co.peerless.seabaas.enums.PerfomanceConfigurationEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.enums.WaiverRequestStatus;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.InsufficientFundsException;
import co.peerless.seabaas.exceptions.InternalErrorException;
import co.peerless.seabaas.exceptions.LoanLiquidationException;
import co.peerless.seabaas.exceptions.LoanModificationException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.exceptions.ObligorLimitException;
import co.peerless.seabaas.model.lms.AdditionalFacilityDetailsModel;
import co.peerless.seabaas.model.lms.ConsumedPortfolioModel;
import co.peerless.seabaas.model.lms.LoanActivityModel;
import co.peerless.seabaas.model.lms.LoanAssetModel;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanRestructuring;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.model.lms.ProductModel;
import co.peerless.seabaas.model.lms.SupportingDocument;
import co.peerless.seabaas.model.lms.WaiverRequestModel;
import co.peerless.seabaas.repository.lms.AdditionalFacilityDetailsRepo;
import co.peerless.seabaas.repository.lms.ConsumedPortfolioRepo;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanAssetRepository;
import co.peerless.seabaas.repository.lms.LoanLiquidationRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanRestructuringRepository;
import co.peerless.seabaas.repository.lms.ProductRepository;
import co.peerless.seabaas.repository.lms.SupportingDocumentRepository;
import co.peerless.seabaas.repository.lms.UniqueIdentifierRepository;
import co.peerless.seabaas.repository.lms.WaiverRequestRepository;
import co.peerless.seabaas.util.*;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAmount;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.acquireLock;
import static co.peerless.seabaas.util.CommonUtil.computeLoanInterestRate;
import static co.peerless.seabaas.util.CommonUtil.convertToWeeks;
import static co.peerless.seabaas.util.CommonUtil.extractBranchCode;
import static co.peerless.seabaas.util.CommonUtil.generateUniqueLoanAccountNumber;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserProfile;
import static co.peerless.seabaas.util.CommonUtil.getCurrentUserToken;
import static co.peerless.seabaas.util.CommonUtil.releaseLock;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.CommonUtil.updateAdditionalDetails;
import static co.peerless.seabaas.util.CommonUtil.updateConsumedPortfolioLimit;

/**
 * Service class responsible for managing loan operations.
 * <p>
 * This service provides the core business logic for managing loans, including functionalities such as
 * creating new loans, retrieving loan details, updating loan information, and processing disbursements.
 * </p>
 **/
@Service
public class LoanService {
    public static final String APPROVED = "Approved";
    public static final String ACTIVE = "ACTIVE";
    public static final String WAIVER_REQUEST_AUTHORITY = "INITIATE_LOAN_WAIVER_REQUESTS";
    public static final String LOAN_MODIFICATION_BOOKING_WRITE_OFF_LIQUIDATION_REQUEST_AUTHORITY = "BOOK_LOAN_OR_LIQUIDATE_LOAN_OR_WRITE_OFF_LOAN";
    public static final String REVIEW_LOAN_MODIFICATION_BOOKING_WRITE_OFF_REQUEST_AUTHORITY = "AUTORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS";

    public static final String PENAL_INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY = "PENAL_INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY";
    public static final String PENAL_INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY = "PENAL_INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY";

    private static final String CUSTOMER_CATEGORY = "Individual";
    public static HashMap<String, String> tokenMap = new HashMap<>();
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepository loanRepository;
    private final LoanActivityRepository loanActivityRepository;
    private final ModelMapper modelMapper;
    private final DisbursementMethodService disbursementMethodService;
    private final RetrieveProductCreditFactoryDetails retrieveProductDetails;
    private final LoanDisbursementService loanDisbursementService;
    private final LoanAssetRepository loanAssetRepository;
    private final SupportingDocumentRepository supportingDocumentRepository;
    private final AuditLogPublisherService auditLogPublisherService;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AccountOpeningClient accountOpeningClient;
    private final LoanRepaymentScheduleServiceV1 loanRepaymentScheduleService;
    private final InAppNotificationService inAppNotificationService;
    private final EmailNotificationService emailNotificationService;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final WaiverRequestRepository waiverRequestRepository;
    private final InvestmentCashLockClient investmentCashLockClient;
    private final AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo;
    private final CustomerProfileRetrieverService customerProfileRetrieverService;
    private final PropConfigs propConfigs;
    private final CommonUtil commonUtil;
    private final ChargeService chargeService;
    private final RedisTemplate<String, String> redisTemplate;
    private final ConsumedPortfolioRepo consumedPortfolioRepo;
    private final ProductRepository productRepository;
    private final LoanLiquidationRepository loanLiquidationRepository;
    private final ObjectMapper objectMapper;
    private final CamsService camsService;
    private final UniqueIdentifierRepository uniqueIdentifierRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final LoanRestructuringRepository loanRestructuringRepository;
    private final LoanRepaymentScheduleService legacyRepaymentSchedule;
    private final ChargeUtilityService chargeUtilityService;
    private final LoanTranchePersistenceService loanTranchePersistenceService;
    LocalDateTime startTime = LocalDateTime.now();
    LoanActivityModel loanActivityModel = new LoanActivityModel();
    ObjectMapper mapper = configuredObjectMapper();
    Map<String, String> loanMap = new HashMap<>();
    @Autowired
    private LoggerUtil log;

    @Autowired
    public LoanService(LoanRepository loanRepository, LoanRequestRepository loanRequestRepository, LoanActivityRepository loanActivityRepository,
                       ModelMapper modelMapper, DisbursementMethodService disbursementMethodService, SupportingDocumentRepository supportingDocumentRepository,
                       InAppNotificationService inAppNotificationService, EmailNotificationService emailNotificationService,
                       RetrieveProductCreditFactoryDetails retrieveProductDetails, LoanDisbursementService loanDisbursementProcessor,
                       LoanAssetRepository loanAssetRepository, AuditLogPublisherService auditLogPublisherService,
                       SystemsAuditUtil systemsAuditUtil, AccountOpeningClient accountOpeningClient, ChargeService chargeService,
                       LoanRepaymentScheduleServiceV1 loanRepaymentScheduleService, PropConfigs propConfigs, CustomerProfileRetrieverService customerProfileRetrieverService,
                       LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, WaiverRequestRepository waiverRequestRepository, InvestmentCashLockClient investmentCashLockClient,
                       AdditionalFacilityDetailsRepo additionalFacilityDetailsRepo,
                       final CommonUtil commonUtil, RedisTemplate<String, String> redisTemplate, ConsumedPortfolioRepo consumedPortfolioRepo, ProductRepository productRepository,
                       LoanLiquidationRepository loanLiquidationRepository,
                       ObjectMapper objectMapper, CamsService camsService, UniqueIdentifierRepository uniqueIdentifierRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, LoanRestructuringRepository loanRestructuringRepository,
                       LoanRepaymentScheduleService legacyRepaymentSchedule, ChargeUtilityService chargeUtilityService,
                       LoanTranchePersistenceService loanTranchePersistenceService) {
        this.loanRepository = loanRepository;
        this.supportingDocumentRepository = supportingDocumentRepository;
        this.loanActivityRepository = loanActivityRepository;
        this.modelMapper = modelMapper;
        this.disbursementMethodService = disbursementMethodService;
        this.retrieveProductDetails = retrieveProductDetails;
        this.loanDisbursementService = loanDisbursementProcessor;
        this.loanAssetRepository = loanAssetRepository;
        this.auditLogPublisherService = auditLogPublisherService;
        this.systemsAuditUtil = systemsAuditUtil;
        this.accountOpeningClient = accountOpeningClient;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
        this.propConfigs = propConfigs;
        this.loanRequestRepository = loanRequestRepository;
        this.inAppNotificationService = inAppNotificationService;
        this.emailNotificationService = emailNotificationService;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.waiverRequestRepository = waiverRequestRepository;
        this.investmentCashLockClient = investmentCashLockClient;
        this.additionalFacilityDetailsRepo = additionalFacilityDetailsRepo;
        this.customerProfileRetrieverService = customerProfileRetrieverService;
        this.commonUtil = commonUtil;
        this.chargeService = chargeService;
        this.redisTemplate = redisTemplate;
        this.consumedPortfolioRepo = consumedPortfolioRepo;
        this.productRepository = productRepository;
        this.loanLiquidationRepository = loanLiquidationRepository;
        this.objectMapper = objectMapper;
        this.camsService = camsService;
        this.uniqueIdentifierRepository = uniqueIdentifierRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.loanRestructuringRepository = loanRestructuringRepository;
        this.legacyRepaymentSchedule = legacyRepaymentSchedule;
        this.chargeUtilityService = chargeUtilityService;
        this.loanTranchePersistenceService = loanTranchePersistenceService;
    }

    public static ObjectMapper configuredObjectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.configure(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN, true);
        objectMapper.enable(SerializationFeature.WRITE_BIGDECIMAL_AS_PLAIN);
        objectMapper.setNodeFactory(JsonNodeFactory.withExactBigDecimals(true));
        return objectMapper;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoan(RequestBodyWrapperDto request) {
        LoanResponseBodyDto loanResponseBody;
        ProductResponseDto product = null;
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = getCurrentUserProfile();
        String token = getCurrentUserToken();
        tokenMap.put("ACCESS_TOKEN", token);


        try {
            CommonUtil.validateCustomerKYCProfile(request, customerProfileRetrieverService);

            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }

            LocalDate businessDate = LocalDate.parse(businessData.getDate());

            LoanTrancheValidationUtil.validateAndNormalizeLoanBookingTranches(
                    request.getLoan(),
                    businessDate
            );

            if (request.getLoan().getIsSlab() != null && request.getLoan().getIsSlab()) {
                if (request.getLoan().getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)
                        || request.getLoan().getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {
                    throw new BadRequestException("Custom repayment not allowed for " + request.getLoan().getRepaymentFrequency());
                }
                if (request.getLoan().getRepaymentStartDate() == null) {
                    throw new BadRequestException("Repayment start date cannot be null");
                }
                List<CustomRepaymentDateRange> sortedRanges = new ArrayList<>(request.getLoan().getRepaymentDateRange());
                sortedRanges.sort(Comparator.comparing(CustomRepaymentDateRange::getRepaymentDate));
                request.getLoan().setRepaymentDateRange(sortedRanges);
                LocalDate startDate = LocalDate.parse(businessData.getDate());
                LocalDate endDate = loanRepaymentScheduleService.calculateLoanEndDate(startDate,
                        request.getLoan().getTenorValue(),
                        request.getLoan().getTenorPeriod().name());
                List<String> errors = CustomDateRangeValidationUtil.validate(request.getLoan(), request.getLoan().getIsSlab(), startDate, endDate);
                if (!errors.isEmpty()) {
                    throw new BadRequestException("Invalid customer repayment " + errors);
                }
            }

            //retrieving the product to validate all the product related checks before creating the loan request
            try {

                product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());

                if (LoanBookingChannel.SMART_ADAPTER.equals(request.getLoan().getLoanBookingChannel())) {

                    List<ChargeRequestDto> derivedCharges =
                            chargeUtilityService.buildDisbursementCharges(product);
                    log.info("Derived charges payload: {}", objectMapper.writeValueAsString(derivedCharges));
                    if (request.getCharges() == null) {
                        request.setCharges(new ArrayList<>());
                    }
                    request.getCharges().addAll(derivedCharges);
                }

                if (request.getLoan().getLoanRequestType().equals(LoanRequestType.BOOKING)) {
                    validateObligorLimitNew(request.getLoan(), token, !request.getLoan().getLoanRequestType().equals(LoanRequestType.RESTRUCTURING));
                }
                boolean isValidationSuccess = commonUtil.validatePortfolio(product, request.getLoan(), false);

                if (!isValidationSuccess) {
                    throw new BadRequestException("The booked loans exceed the portfolio limit. Please try with smaller principal amounts.");
                }

            } catch (Exception e) {
                log.info("LoanService | createLoan | Exception: ", e);
                throw new InternalErrorException("Oops! Something went wrong. Exception detail: " + e.getLocalizedMessage());
            }

//            validateDisbursementDate(request.getLoan());

            //TODO: Should be removed as soon as Kayode implement the email field on the frontend and begins to send email address(es) for email notifications
            // This fetches customer's email from customer-management.
            List<String> notificationEmails = commonUtil.getCustomerNotificationEmailAddresses(request);

            //check if the loan amount is within the product minimum and maximum loan principal
            if (isPrincipalAmountWithinProductMinAndMax(request.getLoan(), product.getResponseData())) {
                //check if the loan tenor is within the product minimum and maximum loan tenor
                if (isLoanTenorWithinProductMinAndMax(request.getLoan(), product)) {
                    LoanRequestModel loanRequestModel = modelMapper.map(request.getLoan(), LoanRequestModel.class);
                    loanRequestModel.setTranches(null);
                    loanRequestModel.setChannel(
                            Optional.ofNullable(request.getLoan())
                                    .map(LoanDto::getLoanBookingChannel)
                                    .map(Object::toString)
                                    .orElse(null)
                    );

                    loanRequestModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(request.getLoan().getTenorPeriod())));
                    loanRequestModel.setLoanAccount(null);
                    loanRequestModel.setIsLoanDraft(false);
                    loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
                    loanRequestModel.setIsLoanRequest(true);
                    loanRequestModel.setIsLoanRecord(false);
                    loanRequestModel.setProductName(product.getResponseData().getName());
                    loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
                    loanRequestModel.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());

                    loanRequestModel.setPreviousPrincipal(request.getLoan().getPrincipal());

                    loanRequestModel.setProductCategoryName(product.getResponseData().getProductCategoryName());
                    loanRequestModel.setProductTypeName(product.getResponseData().getProductTypeName());
                    Timestamp bookingDate = Timestamp.valueOf(LocalDate.parse(businessData.getDate()).atTime(LocalTime.now()));
                    loanRequestModel.setBookingDate(bookingDate);
                    loanRequestModel.setCustomerCategory(
                            request.getLoan().getCustomerCategory() != null && !request.getLoan().getCustomerCategory().isBlank()
                                    ? request.getLoan().getCustomerCategory()
                                    : CUSTOMER_CATEGORY
                    );

                    loanRequestModel.setTranchedDisbursementEnabled(request.getLoan().isTranchedDisbursementEnabled());
                    loanRequestModel.setTrancheRepaymentStrategy(request.getLoan().getTrancheRepaymentStrategy());

                    loanRequestModel.setLoanId(null);
                    loanRequestModel.setEmails(mapper.writeValueAsString(notificationEmails));
                    loanRequestModel.setBaseInterestRate(request.getLoan().getBaseInterestRate() == null ? BigDecimal.ZERO : request.getLoan().getBaseInterestRate());
                    loanRequestModel.setInterestRateSpread(request.getLoan().getInterestRateSpread() == null ? BigDecimal.ZERO : request.getLoan().getInterestRateSpread());
                    loanRequestModel.setInterestRateType(request.getLoan().getInterestRateType() == null ? InterestRateTypeEnum.FIXED : request.getLoan().getInterestRateType());
                    if (request.getLoan().getInterestRate().compareTo(BigDecimal.ZERO) <= 0)
                        loanRequestModel.setInterestRate(computeLoanInterestRate(request.getLoan()));

                    // Set grace period from product configuration
                    if (product.getResponseData().getChargeAndTaxResponse() != null
                            && product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue() > 0) {
                        loanRequestModel.setIsGraceReq(true);
                        loanRequestModel.setGracePeriod(product.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure());
                        loanRequestModel.setGraceValue(product.getResponseData().getChargeAndTaxResponse().getGracePeriodValue());
                    } else {
                        loanRequestModel.setIsGraceReq(false);
                    }

                    // if this field has a value then that means the fees have been modified on the front-end,
                    // so we should apply the new fees provided and not the ones defined on the product.
                    if (request.getCharges() == null)
                        loanRequestModel.setApplyDefaultProductFees(true);

                    if (request.getLoan().getAcctNo() != null) {
                        AccountRetrieverResponseDto.AccountValue accountValue = commonUtil.getCustomerBranchCodeAndValidateAccountNumber(request.getLoan().getDisbursementAccountSource(), request.getLoan().getAcctNo(), request.getLoan().getCustomerId());
                        loanRequestModel.setCustomerBranch(CommonUtil.resolveBranchCodeFromAccount(
                                request.getLoan().getAcctNo(), accountValue, commonUtil, log));
                    }

                    loanRequestModel.setApplicationStage(LoanActivityState.INITIATED);
                    loanRequestModel.setDisbursementAccountSource(request.getLoan().getDisbursementAccountSource());


//                if (request.getLoan().getIsPlacement()) {
//                    //Extract account number from product and set as loan account number for placement loan type
//                    insertLoanAccountForPlacementType(loanRequestModel, product);
//                }

                    commonUtil.updateGateKeeperFields(userProfile, loanRequestModel);

                    //Setup audit meta info
                    AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
                    auditMetaInfoDto.setLoanAmount(request.getLoan().getPrincipal().toString());
                    auditMetaInfoDto.setAccountNumber(request.getLoan().getAcctNo());
                    auditMetaInfoDto.setCustomerName(request.getLoan().getCustomerName());

                    // validate turnover and earnings requirement for loan booking
                    //TODO: We are disabling earning and turnover functionality for the time being
                 /* if (product.getResponseData().getProductEligibilityCriteria().isRequireEarning()) {
                    ProductEligibilityCriteriaDto eligibilityCriteriaDto = product.getResponseData().getProductEligibilityCriteria();
                    double expectedEarnedAmount = 0.00;
                    double actualEarnedAmount = 0.00;
                    String earningType = eligibilityCriteriaDto.getEarnType();
                    Integer earnPeriodValue = eligibilityCriteriaDto.getEarnPeriodValue();
                    String earnPeriod = eligibilityCriteriaDto.getEarnPeriod();
                    BigDecimal earnValue = eligibilityCriteriaDto.getEarnValue();
                    String startDate = null;
                    String endDate = LocalDate.now().toString();
                    startDate = getStartDate(earnPeriodValue, earnPeriod);

                    if ((earningType.equalsIgnoreCase(FIXED_EARNING_TYPE))) {
                        expectedEarnedAmount = earnValue.doubleValue();
                    } else if (earningType.equalsIgnoreCase(PERCENT_EARNING_TYPE)) {
                        expectedEarnedAmount = (earnValue.doubleValue() / 100) * loanDisbursementService.getNewPrincipleAfterEquityDeduction(loanRequestModel);
                    }

                    TransactionResponseBodyDto responseBodyDto = accountTransactionsRetriever.fetchAllTransactionsByAccountIdAndTransactionType(
                            startDate, endDate, loanRequestModel.getDisburseAcct(), "CR");

                    actualEarnedAmount = responseBodyDto.getTransactions().stream()
                            .filter(transaction -> transaction.getTransactionStatus().equalsIgnoreCase("successful"))
                            .mapToDouble(transaction -> transaction.getTransactionAmount().doubleValue())
                            .sum();

                    if (actualEarnedAmount < expectedEarnedAmount) {
                        throw new InsufficientFundsException(
                                String.format("Insufficient TurnOver. Earnings/TurnOver for account number: " +
                                        "%s  for the period: %s to %s is %s.%s which is less than required Turnover by: %s", loanRequestModel.getDisburseAcct(), endDate, startDate, loanRequestModel.getCurrency(), actualEarnedAmount, (expectedEarnedAmount - actualEarnedAmount)));
                    }

                    loanRequestModel.setEarningDuration(earnPeriodValue);
                    loanRequestModel.setTurnOverEarnPeriod(earnPeriod);
                    loanRequestModel.setEarningType(earningType);
                    loanRequestModel.setEarnValue(earnValue);
                }
                 */
                    commonUtil.validateEquityContribution(product, request.getLoan(), loanRequestModel);
                    //validate disbursement details
//                    validateDisbursementDetail(request.getLoan());
                    validateCurrency(request.getLoan(), product);

                    if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0)
                        loanRequestModel.setMoratoriumValue(1);

                    loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
                    LoanRequestModel loanRequest;

                    try {
                        setPenaltyOnLoan(product.getResponseData(), loanRequestModel);
                        loanRequest = loanRequestRepository.save(loanRequestModel);

                        loanTranchePersistenceService.formulateAndPersistTranches(request, loanRequest);

                        if (request.getCharges() != null && !request.getCharges().isEmpty()) {
                            CommonUtil.validateChargeTaxes(request.getCharges(), product.getResponseData().getCode());
                            List<ChargeResponseDto> persistedCharges = chargeService.createChargesInBulkByLoanId(
                                    request.getCharges(),
                                    loanRequest.getRequestId(),
                                    true,
                                    LoanRequestType.RESTRUCTURING.equals(request.getLoan().getLoanRequestType())
                                            ? AccountEventEnum.Restructuring
                                            : AccountEventEnum.Disbursement
                            );
                            loanTranchePersistenceService.allocateAndPersistChargeTaxSnapshots(loanRequest, persistedCharges);
                        }
                        loanResponseBody = commonUtil.getLoanResponseBodyDto(loanRequest, false);
                        if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                            List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanRequest.getRequestId());
                            loanResponseBody.setCollaterals(collaterals);
                        }
                        if (request.getAdditionalFacilityDetails() != null) {
                            AdditionalFacilityDetailsModel facilityDetailsModel = commonUtil.associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), loanRequest.getRequestId());
                            loanResponseBody.setAdditionalFacilityDetails(facilityDetailsModel);
                        }
                    } catch (BadRequestException e) {
                        log.info("LoanService | createLoan | Exception: ", e);
                        throw e;
                    } catch (Exception e) {
                        Throwable rootCause = getRootCause(e);
                        log.error(
                                "LoanService | createLoan | Failed while persisting loan request. error={}, rootCauseType={}, rootCause={}",
                                e.getMessage(),
                                rootCause.getClass().getName(),
                                rootCause.getMessage(),
                                e
                        );
                        log.info("LoanService | createLoan | Oops! Something went wrong. Contact system administrator: " + rootCause.getMessage());
                        e.printStackTrace();
                        throw new InternalErrorException(rootCause.getMessage());
                    }

                    // Generate & persist in-app notification event and send email notifications to reviewers/approvers
                    inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.NEW_LOAN_REQUEST_EVENT,
                            false, loanRequest.getRequestId());
                    emailNotificationService.sendNewLoanRequestsEmailNotification(loanRequest);
                    return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBody);
                } else {
                    log.error("LoanService | createLoan | Loan tenor is outside the range of the product minimum and the product maximum");
                    throw new BadRequestException("Loan tenor is outside the range of the product minimum and the product maximum");
                }
            } else {
                log.error("LoanService | createLoan | Loan amount is outside the range of the product minimum and the product maximum");
                throw new BadRequestException("Loan amount is outside the range of the product minimum and the product maximum");
            }
        } catch (Exception exception) {
            throw exception;
        }
    }

    private void setPenaltyOnLoan(ProductResponseDto.ProductDataDto productDataDto, LoanRequestModel loanRequestModel) {
        if (productDataDto.isHasPenalty() && productDataDto.getChargeAndTaxResponse() != null) {
            loanRequestModel.setPenalInterest(BigDecimal.valueOf(productDataDto.getChargeAndTaxResponse().getInterestRate()));
        } else {
            loanRequestModel.setPenalInterest(BigDecimal.ZERO);
        }
    }

    private void validateObligorLimit(LoanDto loanDto, String token, boolean isALoanBookingRequest) {

        BigDecimal obligorLimit;

        obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY, "Bearer " + token);


        commonUtil.customerWithinAllowedObligorLimit(loanDto, obligorLimit, isALoanBookingRequest);
    }

    public void validateObligorLimitNew(LoanDto loanDto, String token, boolean isALoanBookingRequest) {
        if (loanDto == null || !StringUtils.hasText(loanDto.getCustomerId())) {
            throw new BadRequestException("An error occurred: CustomerId missing!");
        }

        try {
            BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(loanDto.getCustomerId(), token, CUSTOMER_CATEGORY);

            if (obligorLimit == null) {
                log.warn("No obligor limit found for customer: {} - using individual and global limit", loanDto.getCustomerId());
                return;
            }

            commonUtil.customerWithinAllowedObligorLimit(loanDto, obligorLimit, isALoanBookingRequest);

        } catch (ObligorLimitException e) {
            log.error("Failed to validate obligor limit for customer: {}", loanDto.getCustomerId(), e);
            throw new InsufficientFundsException("Unable to validate obligor limit. Please try again later.");
        }
    }

    private void validateDisbursementDate(LoanDto loanDto) {

        if (disbursementMethodService.isDisbursementDateRequired(loanDto.getDisburseMethod()) &&
                (loanDto.getDisburseDate()).compareTo(new Timestamp(System.currentTimeMillis())) < 0) {
            log.info("LoanService | createLoan | Error: {} cannot be scheduled in the past!", loanDto.getDisburseMethod());
            throw new BadRequestException(loanDto.getDisburseMethod() + " cannot be scheduled in the past. Revise the disbursement dates and try again!");
        }
    }

    private void validateDisbursementDetail(LoanDto loanDto) {

        boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(loanDto.getDisburseMethod());

        if ((loanDto.getDisburseDate() == null || loanDto.getDisburseDate().toString().isEmpty()) && disbursementStatus) {
            log.info("LoanService | createLoan | Disbursement option selected requires disbursement date which is not provided!");
            throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
        }
    }

    private void validateCurrency(LoanDto loanDto, ProductResponseDto product) {
        if (!product.getResponseData().getCurrency().equalsIgnoreCase(loanDto.getCurrency())) {
            log.info("LoanService | createLoan | The currency of the selected product does not match the provided currency.");
            throw new BadRequestException("The currency of the selected product does not match the provided currency.");
        }
    }

    @SneakyThrows
    private List<LoanAssetModel> associateCollateralsWithLoan(List<LoanAssetModel> collaterals, UUID loanRequestId) {
        log.info("LoanService | associateCollateralsWithLoan | RequestId: {} | Collateral Req Object: {}", loanRequestId, mapper.writeValueAsString(collaterals));
        List<LoanAssetModel> collateralResponse = new ArrayList<>();
        collaterals.forEach(collateral -> {
            collateral.setRequestId(loanRequestId);
            collateral.setIsRequest(true);
            LoanAssetModel loanAssetModel = loanAssetRepository.save(collateral);
            collateralResponse.add(loanAssetModel);
        });
        log.info("LoanService | associateCollateralsWithLoan | RequestId: {} | Collateral Persisted Object: {}", loanRequestId, mapper.writeValueAsString(collateralResponse));
        return collateralResponse;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanReview(UUID loanId) {
        //Prevent double disbursements
        LoanRequestModel loanRequestModel = loanRequestRepository.findByRequestIdAndStatus(loanId, LoanStatus.PENDING_APPROVAL).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("No pending loan request with loan id: " + loanId + " found"));
        LoanRequestModel original = loanRequestModel;
        LoanResponseBodyDto loanResponse;
        startTime = LocalDateTime.now();
        StringBuilder changedFields = new StringBuilder();

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        updateLoanRequestForReview(loanRequestModel, userProfile);

        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        //Setup audit meta info
        auditMetaInfoDto.setLoanAmount(loanRequestModel.getPrincipal().toString());
        auditMetaInfoDto.setAccountNumber(loanRequestModel.getAcctNo());
        auditMetaInfoDto.setCustomerName(loanRequestModel.getCustomerName());
        auditMetaInfoDto.setLoanProductName(loanRequestModel.getProductName());

        if (loanRequestModel.getSuperUser() != null && loanRequestModel.getSuperUser()) {
            LoanCheckerRequestDto checkerRequestDto = createCheckerRequestDto();

            commonUtil.logLoanActivities(loanId, "INITIATED", "Individual loan request booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
            
            loanResponse = initiateDisbursementAndApproval(loanRequestModel, checkerRequestDto, auditMetaInfoDto);

            //Setup audit meta info
            auditMetaInfoDto.setLoanEntryInformation(loanResponse.getLoanAccount());
            auditMetaInfoDto.setInterestRate(loanResponse.getLoan().getInterestRate());
            auditMetaInfoDto.setTenorValue(loanResponse.getLoan().getTenorValue());
            auditMetaInfoDto.setTenorPeriod(loanResponse.getLoan().getTenorPeriod());

            try {
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "", startTime, "New Booking", "",
                        auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), loanResponse.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                        loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);
            } catch (JsonProcessingException e) {
                log.error("Error while populating audit log: {}", e.getMessage());
            }

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
        }

        LoanRequestModel result = loanRequestRepository.save(loanRequestModel);
        loanResponse = commonUtil.getLoanResponseBodyDto(result, false);
        try {
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "", startTime, "Loan Booking Request", "",
                    auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), loanResponse.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                    loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);
        } catch (JsonProcessingException e) {
            log.error("Error while populating audit log: {}", e.getMessage());
        }
        commonUtil.logLoanActivities(loanId, "INITIATED", "Individual loan booking initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestRestructuringModification(UUID loanId, LoanModificationRequest request) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        ProductResponseDto product = null;
        String changedFields = "";
        ObjectNode changedFieldsNode = null;
        LoanModel loan = null;

        try {
            try {
                product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
            } catch (NotFoundException ex) {
                log.error("Error while retrieving product details: {}", ex.getMessage());
                throw new NotFoundException("Product with product id: " + request.getLoan().getProductId() + " not found");
            }

            EocDateChangeResponse.Value businessData = camsService.eocDate();
            if (businessData == null || businessData.getDate() == null) {
                throw new BadRequestException("Error retrieving business date");
            }

            mapper.registerModule(new JavaTimeModule());
            tokenMap.put("ACCESS_TOKEN", token);

            loan = getDisbursedLoan(loanId, "modified");
            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan, true);
            LocalDate businessDate = LocalDate.parse(businessData.getDate());

            LoanRequestModel loanRequestModel = modelMapper.map(request.getLoan(), LoanRequestModel.class);
            loanRequestModel.setCustomerId(loan.getCustomerId());
            loanRequestModel.setAcctNo(loan.getAcctNo());
            loanRequestModel.setCustomerName(loan.getCustomerName());
            loanRequestModel.setProductId(loan.getProductId());
            loanRequestModel.setProductName(loan.getProductName());
            loanRequestModel.setBvn(loan.getBvn());

            Timestamp restructureTimestamp = Timestamp.valueOf(businessDate.atStartOfDay());
            loanRequestModel.setBookingDate(request.getLoan().getGenerateAccount() ? restructureTimestamp : loan.getBookingDate() );
            loanRequestModel.setDisburseDate(loan.getDisburseDate());
            loanRequestModel.setInterestValueScheduledDate(
                    request.getLoan().getInterestValueScheduledDate() != null
                            ? request.getLoan().getInterestValueScheduledDate()
                            : restructureTimestamp
            );

            BigDecimal difference = request.getLoan().getPrincipal()
                    .subtract(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());

            if (difference.compareTo(BigDecimal.ZERO) <= 0) {
                loanRequestModel.setInitiateDisbursement(false);
            } else {
                loanRequestModel.setDisburseAmount(roundBigDecimalAmount(difference));
            }

            LoanTermsDto loanTermRequest = new LoanTermsDto();
            loanTermRequest.setPrincipal(request.getLoan().getPrincipal());
            loanTermRequest.setTenorValue(request.getLoan().getTenorValue());
            loanTermRequest.setTenorPeriod(request.getLoan().getTenorPeriod());
            loanTermRequest.setInterestRate(request.getLoan().getInterestRate());
            loanTermRequest.setRepaymentStartDate(request.getLoan().getRepaymentStartDate());
            loanTermRequest.setRepaymentPattern(request.getLoan().getRepaymentPattern());

            LoanTermsDto determinedLoanTerms =
                    commonUtil.determineLoanTerms(loanTermRequest, loan, loanOutstandingBalanceDto);

            boolean isValidationSuccess = commonUtil.validatePortfolio(product, request.getLoan(), true);
            if (!isValidationSuccess) {
                throw new BadRequestException(
                        "The Principal top-up amount has exceeded the portfolio limit. Please try with smaller principal amounts."
                );
            }

            if (loanRequestModel.getDisburseAmount() != null) {
                validateDisbursementDate(request.getLoan());
            }

            loanRequestModel.setTenorPeriod(determinedLoanTerms.getTenorPeriod());
            loanRequestModel.setTenorValue(determinedLoanTerms.getTenorValue());
            loanRequestModel.setPrincipal(determinedLoanTerms.getPrincipal());
            loanRequestModel.setInterestRate(determinedLoanTerms.getInterestRate());

            LocalDate effectiveStartDate = loanRequestModel.getInterestValueScheduledDate() != null
                    ? loanRequestModel.getInterestValueScheduledDate().toLocalDateTime().toLocalDate()
                    : businessDate;

            LoanDto maturityComputationDto = new LoanDto();
            maturityComputationDto.setTenorValue(determinedLoanTerms.getTenorValue());
            maturityComputationDto.setTenorPeriod(determinedLoanTerms.getTenorPeriod());
            maturityComputationDto.setRepaymentFrequency(request.getLoan().getRepaymentFrequency());
            maturityComputationDto.setRepaymentPattern(request.getLoan().getRepaymentPattern());
            maturityComputationDto.setIsSlab(request.getLoan().getIsSlab());
            maturityComputationDto.setRepaymentDateRange(request.getLoan().getRepaymentDateRange());

            loanRequestModel.setLoanMaturityDate(
                    loanRepaymentScheduleService.computeProvisionalMaturityDate(
                            maturityComputationDto,
                            effectiveStartDate,
                            product
                    )
            );

            LoanDto updatedLoanDetailsCopy = new LoanDto();
            modelMapper.map(loanRequestModel, updatedLoanDetailsCopy);
            updatedLoanDetailsCopy.setInterestRate(loan.getInterestRate());
            updatedLoanDetailsCopy.setPrincipal(determinedLoanTerms.getPrincipal());
            updatedLoanDetailsCopy.setInterestRate(determinedLoanTerms.getInterestRate());
            updatedLoanDetailsCopy.setTenorPeriod(determinedLoanTerms.getTenorPeriod());
            updatedLoanDetailsCopy.setTenorValue(determinedLoanTerms.getTenorValue());

            LoanDto originalLoanDto = convertToLoanDto(loan);
            changedFieldsNode = commonUtil.getChangedFieldsV2(originalLoanDto, updatedLoanDetailsCopy);
            changedFields = mapper.writeValueAsString(changedFieldsNode);

            loanRequestModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(request.getLoan().getTenorPeriod())));
            loanRequestModel.setSuperUser(userProfile.getIs_superuser());
            loanRequestModel.setLoanAccount(loan.getLoanAccount());
            loanRequestModel.setIsLoanDraft(loan.getIsLoanDraft());
            loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
            loanRequestModel.setIsLoanRequest(true);
            loanRequestModel.setIsLoanRecord(false);
            loanRequestModel.setProductName(product.getResponseData().getName());
            loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
            loanRequestModel.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
            loanRequestModel.setLoanId(loanId);
            loanRequestModel.setEmails(mapper.writeValueAsString(request.getLoan().getEmails()));
            loanRequestModel.setChangedColumns(changedFields);

            loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanRequestModel.setDisbursementAccountSource(request.getLoan().getDisbursementAccountSource());
            commonUtil.updateGateKeeperFields(userProfile, loanRequestModel);
            loanRequestModel.setLoanRequestType(LoanRequestType.RESTRUCTURING);

            validateDisbursementDetail(request.getLoan());
            validateCurrency(request.getLoan(), product);

            if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0) {
                loanRequestModel.setMoratoriumValue(1);
            }

            loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);

            LoanRequestModel createdLoanRequest = loanRequestRepository.save(loanRequestModel);

            LoanResponseBodyDto loanRequestResponse = commonUtil.getLoanResponseBodyDto(createdLoanRequest, false);

            systemsAuditUtil.populateSuccessCall(
                    auditLogPublisherService,
                    mapper.writeValueAsString(changedFieldsNode.get("newData")),
                    mapper.writeValueAsString(changedFieldsNode.get("oldData")),
                    startTime,
                    "Loan Modification Request",
                    "",
                    "",
                    "",
                    loan.getLoanAccount(),
                    loanRequestModel.getPrincipal().toString(),
                    loanRequestModel.getProductName(),
                    loanRequestModel.getCustomerNumber(),
                    loanRequestModel.getAcctNo(),
                    httpServletRequest
            );

            commonUtil.logLoanActivities(
                    loanId,
                    "RESTRUCTURING-REQUEST",
                    "Individual loan restructuring request initiated by " + userProfile.getFirstname(),
                    userProfile,
                    "REVIEW",
                    loanActivityRepository
            );

            inAppNotificationService.generateInAppNotificationEvent(
                    NotificationEventType.NEW_LOAN_REQUEST_EVENT,
                    false,
                    createdLoanRequest.getRequestId()
            );
            emailNotificationService.sendNewLoanRequestsEmailNotification(createdLoanRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanRequestResponse);

        } catch (Exception e) {
            try {
                startTime = LocalDateTime.now();
                systemsAuditUtil.populateUnsuccessfulCall(
                        auditLogPublisherService,
                        changedFieldsNode == null ? "" : mapper.writeValueAsString(changedFieldsNode.get("newData")),
                        changedFieldsNode == null ? "" : mapper.writeValueAsString(changedFieldsNode.get("oldData")),
                        startTime,
                        "Loan Modification Request",
                        "",
                        "",
                        "",
                        loan == null ? "" : loan.getLoanAccount(),
                        request.getLoan().getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(),
                        loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(),
                        httpServletRequest
                );
            } catch (Exception ex) {
                log.info("LoanService | requestRestructuringModification | Exception: {}", ex.getLocalizedMessage());
            }

            log.info("LoanService | requestRestructuringModification | Exception: ", e);
            throw e;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestPerformingLoanModification(UUID loanId, LoanModificationRequest request) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();


        ProductResponseDto product = null;
        String changedFields = "";
        ObjectNode changedFieldsNode = null;
        LoanModel loan = null;
        try {

            try {
                product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
            } catch (NotFoundException ex) {
                log.error("Error while retrieving product details: {}", ex.getMessage());
                throw new NotFoundException("Product with product id: " + request.getLoan().getProductId() + " not found");
            }

            mapper.registerModule(new JavaTimeModule());

            tokenMap.put("ACCESS_TOKEN", token);

            validateThatUserHasLoanModificationCreationWriteOffAuthority(userProfile, true, request.getWaiverRequest() == null);

            validateThatLoanTermIsWithinProductMinMax(request.getLoan(), request.getWaiverRequest(), product);

            validateThatNoModificationRequestExists(loanId);
            loan = getDisbursedLoan(loanId, "modified");

//            validateCustomerAndProductDetails(request.getLoan(), loan);

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loan, true);

            LoanRequestModel loanRequestModel = modelMapper.map(request.getLoan(), LoanRequestModel.class);
            //This check is to ensure that customer details and product details can't be changed
            loanRequestModel.setCustomerId(loan.getCustomerId());
            loanRequestModel.setAcctNo(loan.getAcctNo());
            loanRequestModel.setCustomerName(loan.getCustomerName());
            loanRequestModel.setProductId(loan.getProductId());
            loanRequestModel.setProductName(loan.getProductName());
            loanRequestModel.setBvn(loan.getBvn());
            loanRequestModel.setBookingDate(loan.getBookingDate());
            loanRequestModel.setPreviousPrincipal(loan.getPreviousPrincipal());


            validateNewPrincipalAndUpdateLoanRequest(request.getLoan().getPrincipal(), loanOutstandingBalanceDto.getTotalPrincipalOwed(), loanRequestModel);

            LoanTermsDto loanTermRequest = new LoanTermsDto();
            loanTermRequest.setPrincipal(request.getLoan().getPrincipal());
            loanTermRequest.setTenorValue(request.getLoan().getTenorValue());
            loanTermRequest.setTenorPeriod(request.getLoan().getTenorPeriod());
            loanTermRequest.setInterestRate(request.getLoan().getInterestRate());
            loanTermRequest.setRepaymentStartDate(request.getLoan().getRepaymentStartDate());
            loanTermRequest.setRepaymentPattern(request.getLoan().getRepaymentPattern());
            //This is to check if any loan term was modified
            LoanTermsDto determinedLoanTerms = commonUtil.determineLoanTerms(loanTermRequest, loan, loanOutstandingBalanceDto);

//            validateObligorLimit(request.getLoan(), token, false);
            validateObligorLimitNew(request.getLoan(), token, false);

//            boolean isValidationSuccess = commonUtil.validatePortfolioLimit(product, request.getLoan(), true);
            boolean isValidationSuccess = commonUtil.validatePortfolio(product, request.getLoan(), true);

            if (!isValidationSuccess) {
                throw new BadRequestException("The Principal top-up amount has exceeded the portfolio limit. Please try with smaller principal amounts.");
            }

            if (loanRequestModel.getDisburseAmount() != null) {
                validateDisbursementDate(request.getLoan());
            }

            /*
            if (!request.getLoan().isRepaymentStartDateValid()) {
                throw new BadRequestException("Repayment start date cannot be before today");
            }

             */

            LoanDto updatedLoanDetailsCopy = new LoanDto();
            modelMapper.map(loanRequestModel, updatedLoanDetailsCopy);
            updatedLoanDetailsCopy.setInterestRate(loan.getInterestRate());
            updatedLoanDetailsCopy.setPrincipal(determinedLoanTerms.getPrincipal());
            updatedLoanDetailsCopy.setInterestRate(determinedLoanTerms.getInterestRate());
            updatedLoanDetailsCopy.setTenorPeriod(determinedLoanTerms.getTenorPeriod());
            updatedLoanDetailsCopy.setTenorValue(determinedLoanTerms.getTenorValue());


            // Capture the current state of the existing loan before updates
            LoanDto originalLoanDto = convertToLoanDto(loan);
            changedFieldsNode = commonUtil.getChangedFieldsV2(originalLoanDto, updatedLoanDetailsCopy);
            changedFields = mapper.writeValueAsString(changedFieldsNode);


            loanRequestModel.setTenorPeriod(LoanTenorPeriod.valueOf(String.valueOf(request.getLoan().getTenorPeriod())));
            loanRequestModel.setSuperUser(userProfile.getIs_superuser());
            loanRequestModel.setLoanAccount(loan.getLoanAccount());
            loanRequestModel.setIsLoanDraft(loan.getIsLoanDraft());
            loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
            loanRequestModel.setIsLoanRequest(true);
            loanRequestModel.setIsLoanRecord(false);
            loanRequestModel.setProductName(product.getResponseData().getName());
            loanRequestModel.setLoanTypeId(product.getResponseData().getProductTypeId());
            loanRequestModel.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
            loanRequestModel.setLoanId(loanId);
            loanRequestModel.setEmails(mapper.writeValueAsString(request.getLoan().getEmails()));
            //loanRequestModel.setEmail(request.getLoan().getEmail());
            loanRequestModel.setTenorPeriod(determinedLoanTerms.getTenorPeriod());
            loanRequestModel.setTenorValue(determinedLoanTerms.getTenorValue());
            loanRequestModel.setPrincipal(determinedLoanTerms.getPrincipal());
            loanRequestModel.setInterestRate(determinedLoanTerms.getInterestRate());
            loanRequestModel.setChangedColumns(changedFields);

            loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanRequestModel.setDisbursementAccountSource(request.getLoan().getDisbursementAccountSource());
            loanRequestModel.setRelationshipOfficerName(loan.getRelationshipOfficerName());
            loanRequestModel.setRelationshipOfficerBranch(loan.getRelationshipOfficerBranch());
            loanRequestModel.setRelationshipOfficer(loan.getRelationshipOfficer());
            loanRequestModel.setRelationshipOfficerEmail(loan.getRelationshipOfficerEmail());
            loanRequestModel.setRelationshipOfficerCode(loan.getRelationshipOfficerCode());
            commonUtil.updateGateKeeperFields(userProfile, loanRequestModel);

            if (request.getWaiverRequest() != null) {
                loanRequestModel.setLoanRequestType(LoanRequestType.WAIVER_MODIFICATION);
            } else {
                loanRequestModel.setLoanRequestType(LoanRequestType.MODIFICATION);
            }

            //validate disbursement details
            validateDisbursementDetail(request.getLoan());
            validateCurrency(request.getLoan(), product);

            if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0) {
                loanRequestModel.setMoratoriumValue(1);
            }

            loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
            LoanRequestModel createdLoanRequest;

            createdLoanRequest = loanRequestRepository.save(loanRequestModel);

            if (request.getWaiverRequest() != null) {
                buildAndStoreWaiverRequest(loanId, createdLoanRequest.getRequestId(), userProfile, request);
            }

            if (request.getCollateral() != null && !request.getCollateral().isEmpty()) {
                // Fetch collateral already saved for this loan
                List<LoanAssetModel> existingAssetList = loanAssetRepository.findAllByLoanIdAndIsRequestFalse(loan.getLoanId());

                // Map existing assets by their IDs for quick lookup
                Map<UUID, LoanAssetModel> existingAssetMap = existingAssetList.stream()
                        .collect(Collectors.toMap(LoanAssetModel::getId, asset -> asset));

                // Iterate over received collaterals
                List<LoanAssetModel> newAssets = new ArrayList<>();
                for (LoanAssetModel receivedAsset : request.getCollateral()) {
                    LoanAssetModel existingAsset = existingAssetMap.get(receivedAsset.getId());
                    if (existingAsset != null) {
                        // Update existing asset
                        LoanAssetModel assetModelRequest = new LoanAssetModel();
                        assetModelRequest.setAssetValue(receivedAsset.getAssetValue());
                        assetModelRequest.setFileUrl(receivedAsset.getFileUrl());
                        assetModelRequest.setDocumentName(receivedAsset.getDocumentName());
                        assetModelRequest.setDescription(receivedAsset.getDescription());
                        assetModelRequest.setDocumentId(receivedAsset.getDocumentId());
                        assetModelRequest.setCashInvestmentBookingId(receivedAsset.getCashInvestmentBookingId());
                        assetModelRequest.setIsCashCollateral(receivedAsset.getIsCashCollateral());
                        assetModelRequest.setDocumentReferenceId(receivedAsset.getDocumentReferenceId());
                        assetModelRequest.setContractId(receivedAsset.getContractId());
                        assetModelRequest.setRequestId(createdLoanRequest.getRequestId());
                        assetModelRequest.setId(existingAsset.getId());
                        assetModelRequest.setLoanId(existingAsset.getLoanId());

                        //Create a Json to store the modification on the loan asset
                        String assetJson = mapper.writeValueAsString(assetModelRequest);
                        existingAsset.setModificationRequestData(assetJson);
                        loanAssetRepository.save(existingAsset);
                    } else {
                        // Collect new asset
                        receivedAsset.setRequestId(createdLoanRequest.getRequestId());
                        newAssets.add(receivedAsset);
                    }
                }

                // If there are new collaterals, associate them with the loan
                if (!newAssets.isEmpty()) {
                    associateCollateralsWithLoan(newAssets, createdLoanRequest.getRequestId());
                }
            }

            if (request.getAdditionalFacilityDetails() != null) {
                commonUtil.associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), loanRequestModel.getRequestId());
            }

            LoanResponseBodyDto loanRequestResponse = commonUtil.getLoanResponseBodyDto(createdLoanRequest, false);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedFieldsNode.get("newData")), mapper.writeValueAsString(changedFieldsNode.get("oldData")), startTime, "Loan Modification Request", "",
                    "", "", loan.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                    loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);

            commonUtil.logLoanActivities(loanId, "MODIFICATION-REQUEST", "Individual loan modification request initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
            // Generate & persist in-app notification event and send email notifications to reviewers/approvers
            inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.NEW_LOAN_REQUEST_EVENT,
                    false, createdLoanRequest.getRequestId());
            emailNotificationService.sendNewLoanRequestsEmailNotification(createdLoanRequest);
            if (loanRequestModel.getSuperUser()) {
                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setRequestId(loanRequestResponse.getRequestId());
                requestReviewDto.setApproverComment("Approved by Super User");
                requestReviewDto.setIsOverdraw(true);
//                CompletableFuture.supplyAsync(() -> reviewLoanModificationRequest(requestReviewDto));
                reviewLoanModificationRequest(requestReviewDto);
            }
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanRequestResponse);


        } catch (Exception e) {
            try {
                startTime = LocalDateTime.now();
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, changedFieldsNode == null ? "" : mapper.writeValueAsString(changedFieldsNode.get("newData")),
                        changedFieldsNode == null ? "" : mapper.writeValueAsString(changedFieldsNode.get("oldData")), startTime, "Loan Modification Request", "",
                        "", "", loan == null ? "" : loan.getLoanAccount(), request.getLoan().getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(), loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception ex) {
                log.info("LoanService | modifyLoan | Exception: {}", ex.getLocalizedMessage());
            }
            log.info("LoanService | modifyLoan | Exception: ", e);
            throw e;
        }

    }

    @Transactional(rollbackFor = Exception.class)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> requestLoanWriteOff(UUID loanId, WriteOffLoanRequestDto request) {

        LoanModel loanModel = null;
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        try {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            validateThatUserHasLoanModificationCreationWriteOffAuthority(userProfile, true, true);

            Optional<LoanRequestModel> loanRequestModelOptional = loanRequestRepository
                    .findByLoanIdAndLoanRequestTypeAndApplicationStage(loanId, LoanRequestType.WRITE_OFF, LoanActivityState.IN_REVIEW);

            if (loanRequestModelOptional.isPresent()) {
                throw new BadRequestException("There is a pending write off request on this loan");
            }

            loanModel = getDisbursedLoan(loanId, "written off");
            String creatorFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

            LoanRequestModel loanRequestModel = modelMapper.map(loanModel, LoanRequestModel.class);
            loanRequestModel.setLoanId(loanId);
            loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
            loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanRequestModel.setLoanRequestType(LoanRequestType.WRITE_OFF);
            loanRequestModel.setPerformanceCategoryGroup(PerfomanceConfigurationEnum.Closed);
            loanRequestModel.setIsLoanRequest(true);
            loanRequestModel.setIsLoanRecord(false);

            commonUtil.updateGateKeeperFields(userProfile, loanRequestModel);
            LoanRequestModel updatedLoanRequest = loanRequestRepository.save(loanRequestModel);

            //Store supporting document on the DB
            if (request.getSupportingDocument() != null) {
                SupportingDocument supportingDocument = new SupportingDocument();
                supportingDocument.setRequestId(updatedLoanRequest.getRequestId());
                supportingDocument.setDocumentReferenceId(request.getSupportingDocument().getDocumentReferenceId());
                supportingDocument.setFileName(request.getSupportingDocument().getFileName());
                supportingDocument.setUrl(request.getSupportingDocument().getUrl());
                supportingDocument.setStatus(DocumentStatus.PENDING);
                supportingDocument.setLoanId(loanId);
                supportingDocument.setRequestType(LoanRequestType.WRITE_OFF);
                supportingDocument.setCreatedAt(LocalDateTime.now());
                supportingDocument.setCreatedBy(creatorFullName);
                supportingDocument.setCreatedById(userProfile.getId());
                supportingDocumentRepository.save(supportingDocument);
            }

            if (Boolean.TRUE.equals(userProfile.getIs_superuser())) {

                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setRequestId(updatedLoanRequest.getRequestId());
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setApproverComment("Approved by Superuser");
                return reviewLoanWriteOffRequest(requestReviewDto);
            }


            LoanResponseBodyDto loanResponseBodyDto = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);

            commonUtil.logLoanActivities(loanId, "WRITE-OFF-REQUEST", "Loan write off request initiated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);


            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "Loan Write Off Request", "",
                    "", "", loanModel == null ? "" : loanModel.getLoanAccount(), loanRequestModel.getPrincipal().toString(),
                    loanRequestModel.getProductName(), loanRequestModel.getCustomerNumber(), loanRequestModel.getAcctNo(), httpServletRequest);


            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBodyDto);

        } catch (Exception e) {
            try {
                startTime = LocalDateTime.now();

                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "Loan Write Off Request", "",
                        "", "", loanModel == null ? "" : loanModel.getLoanAccount(), loanModel == null ? "" : loanModel.getPrincipal().toString(),
                        loanModel == null ? "" : loanModel.getProductName(), loanModel == null ? "" : loanModel.getCustomerNumber(), loanModel == null ? "" : loanModel.getAcctNo(), httpServletRequest);
            } catch (Exception ex) {
                log.info("LoanService | writeOffLoan | Exception: {}", ex.getLocalizedMessage());
            }
            log.info("LoanService | writeOffLoan | Exception: {}", e.getMessage(), e);
            throw e;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> reviewLoanWriteOffRequest(RequestReviewDto requestReviewDto) {

        LoanModel loanModel = null;
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        try {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            validateThatUserHasLoanModificationCreationWriteOffAuthority(userProfile, false, true);

            LoanRequestModel loanRequestModel = loanRequestRepository
                    .findByRequestIdAndLoanRequestTypeAndApplicationStage(requestReviewDto.getRequestId(),
                            LoanRequestType.WRITE_OFF, LoanActivityState.IN_REVIEW)
                    .orElseThrow(() -> new BadRequestException("There is no pending write off request on this loan"));

            String reviewerFullName = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname());

            loanModel = getDisbursedLoan(loanRequestModel.getLoanId(), "written off");

            loanModel.setLastModifiedBy(reviewerFullName);
            loanModel.setLastModifiedById(userProfile.getId());
            loanModel.setLastModifiedDate(getCurrentTimestamp());

            List<SupportingDocument> supportingDocuments = supportingDocumentRepository
                    .findByRequestIdAndStatus(loanRequestModel.getRequestId(), DocumentStatus.PENDING);


            //Treat a rejected review
            if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.REJECTED)) {
                loanRequestModel.setStatus(LoanStatus.CLOSED_REJECTED);
                loanRequestModel.setApplicationStage(LoanActivityState.IN_ISSUE);
                LoanRequestModel updatedLoanRequest = loanRequestRepository.save(loanRequestModel);

                //Update supporting document status
                updateSupportingDocument(supportingDocuments, DocumentStatus.REJECTED, reviewerFullName, userProfile);

                // Generate & persist in-app notification event and send email notifications to borrower and initiator
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT,
                        false, loanRequestModel.getRequestId());
                emailNotificationService.sendEmailNotificationOnLoanRejectionAction(loanRequestModel);

                commonUtil.logLoanActivities(loanModel.getLoanId(), "REJECT-WRITE-OFF-REQUEST", "Loan write off request rejected by " + userProfile.getFirstname(), userProfile, "CLOSED-REQUEST", loanActivityRepository);

                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "Rejection of a loan write-off request", "",
                        "", "", loanModel.getLoanAccount(), loanModel.getPrincipal().toString(),
                        loanModel.getProductName(), loanModel.getCustomerNumber(), loanModel.getAcctNo(), httpServletRequest);

                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false));

            }


            loanModel.setLoanRequestType(LoanRequestType.WRITE_OFF);
            loanModel.setApplicationStage(LoanActivityState.CLOSED);
            loanModel.setStatus(LoanStatus.CLOSED_WRITTEN_OFF);
            loanModel.setPerformanceCategoryGroup(PerfomanceConfigurationEnum.Closed);
            LoanModel updatedLoan = loanRepository.save(loanModel);

            //Store the loan request model

            loanRequestModel.setStatus(LoanStatus.APPROVED);
            loanRequestModel.setApplicationStage(LoanActivityState.APPROVED);
            loanRequestModel.setLastModifiedBy(reviewerFullName);
            loanRequestModel.setLastModifiedById(userProfile.getId());
            loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
            loanRequestRepository.save(loanRequestModel);

            //Update supporting document status
            updateSupportingDocument(supportingDocuments, DocumentStatus.APPROVED, reviewerFullName, userProfile);

            LoanResponseBodyDto loanResponseBodyDto = commonUtil.getLoanResponseBodyDto(updatedLoan, false);

            commonUtil.logLoanActivities(loanModel.getLoanId(), "APPROVED-WRITE-OFF-REQUEST", "Loan write off request approved by " + userProfile.getFirstname(), userProfile, "CLOSED-WRITTEN-OFF", loanActivityRepository);


            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "Approval of a loan write-off request", "",
                    "", "", loanModel.getLoanAccount(), loanModel.getPrincipal().toString(),
                    loanModel.getProductName(), loanModel.getCustomerNumber(), loanModel.getAcctNo(), httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponseBodyDto);

        } catch (Exception e) {
            try {
                startTime = LocalDateTime.now();
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "Loan write-off review", "",
                        "", "", loanModel == null ? "" : loanModel.getLoanAccount(), loanModel == null ? "" : loanModel.getPrincipal().toString(),
                        loanModel == null ? "" : loanModel.getProductName(), loanModel == null ? "" : loanModel.getCustomerNumber(),
                        loanModel == null ? "" : loanModel.getAcctNo(), httpServletRequest);
            } catch (Exception ex) {
                log.info("LoanService | ReviewWriteOffLoan | Exception: {}", ex.getLocalizedMessage());
            }
            log.info("LoanService | ReviewWriteOffLoan | Exception: {}", e.getMessage(), e);
            throw new LoanModificationException("An exception has occurred while writing off a loan: error message: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrievePerformingForModificationByLoanId(UUID loanId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanModel existingLoan = getLoanForModification(loanId, "modified");

        LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(existingLoan, false);
        LoanRepaymentDto loanRepayment = loanOutstandingBalanceCalculator.formulateLoanRepaymentsDto(existingLoan);

        log.info("LoanService | retrievePerformingLoanForModificationByLoanId |  successfully fetched principal balance and remaining tenor count");
        loanResponse.getLoan().setTenorPeriod(LoanTenorPeriod.DAYS);
        loanResponse.setLoanRepayments(loanRepayment);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", "",
                "", "", existingLoan.getLoanAccount(), existingLoan.getPrincipal().toString(), existingLoan.getProductName(), existingLoan.getCustomerNumber(), existingLoan.getAcctNo(), httpServletRequest);


        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    //    @SneakyThrows
//    @Transactional(rollbackFor = Exception.class)
    public ResponseBodyWrapperDto<LoanResponseBodyDto> reviewLoanModificationRequest(RequestReviewDto requestReviewDto) {


        LoanModel loanRecordToBeModified = null;
        LoanRequestModel loanRequestModel = null;
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();

        JsonNode changedColumnNode = null;
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        try {
            String reviewer = "";


            //Validate that user has the right to review loan modification
            validateThatUserHasLoanModificationCreationWriteOffAuthority(userProfile, false, true);

            reviewer = String.format(userProfile.getFirstname() + " " + userProfile.getLastname());
            List<LoanRequestType> modificationRequestTypes = List.of(LoanRequestType.MODIFICATION, LoanRequestType.WAIVER_MODIFICATION);

            loanRequestModel = loanRequestRepository
                    .findByRequestIdAndStatus(requestReviewDto.getRequestId(), LoanStatus.PENDING_APPROVAL).stream().findFirst().orElse(null);

            WaiverRequestModel waiverRequestModel = waiverRequestRepository.findByRequestId(requestReviewDto.getRequestId()).orElse(null);


            if (loanRequestModel == null) {
                log.info("LoanService | reviewLoanModificationRequest | LoanRequestModel not found");
                throw new LoanModificationException("There is no request pending approval for this request id: "
                        + requestReviewDto.getRequestId(), HttpStatus.NOT_FOUND);
            }

            if (!modificationRequestTypes.contains(loanRequestModel.getLoanRequestType())) {
                throw new LoanModificationException("This request is not a modification request", HttpStatus.BAD_REQUEST);
            }

            UUID loanId = loanRequestModel.getLoanId();

            loanRecordToBeModified = loanRepository.findByLoanId(loanId)
                    .orElseThrow(() -> new LoanModificationException("There is no loan with this id: " + loanId, HttpStatus.NOT_FOUND));

            LoanModel originalLoanSnapshot = new LoanModel();
            BeanUtils.copyProperties(loanRecordToBeModified, originalLoanSnapshot);

            String branchCode = "HQ";
            if (userProfile.getBranch_code() != null && !userProfile.getBranch_code().isEmpty()) {
                branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
            }
            loanRequestModel.setReviewedBy(reviewer);
            loanRequestModel.setReviewedById(userProfile.getId());
            loanRequestModel.setReviewedDate(getCurrentTimestamp());
            loanRequestModel.setReviewer(reviewer);
            loanRequestModel.setReviewerBranch(branchCode);
            loanRequestModel.setLastModifiedById(userProfile.getId());
            loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
            loanRequestModel.setLastModifiedBy(reviewer);
            loanRequestModel.setLoanAccount(loanRecordToBeModified.getLoanAccount());

            //Extract changed columns
            changedColumnNode = mapper.readTree(loanRequestModel.getChangedColumns());

            //Treat a rejected review
            if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.REJECTED)) {
                loanRequestModel.setStatus(LoanStatus.CLOSED_REJECTED);
                loanRequestModel.setApplicationStage(LoanActivityState.IN_ISSUE);
                LoanRequestModel updatedLoanRequest = loanRequestRepository.save(loanRequestModel);

                // Generate & persist in-app notification event and send email notifications to borrower and initiator
                inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT,
                        false, loanRequestModel.getRequestId());
                emailNotificationService.sendEmailNotificationOnLoanRejectionAction(loanRequestModel);


                commonUtil.logLoanActivities(loanId, "REJECTED", "Loan modification request rejected by " + userProfile.getFirstname(), userProfile, "CLOSED-REQUEST", loanActivityRepository);

                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedColumnNode.get("newData")), mapper.writeValueAsString(changedColumnNode.get("oldData")), startTime, "Rejection of a loan modification request", "",
                        "", "", updatedLoanRequest.getLoanAccount(), updatedLoanRequest.getPrincipal().toString(),
                        updatedLoanRequest.getProductName(), updatedLoanRequest.getCustomerNumber(), updatedLoanRequest.getAcctNo(), httpServletRequest);
                return new ResponseBodyWrapperDto<>(createResponseStatusDto(), commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false));

            }

            if (loanRequestModel.getLoanRequestType().equals(LoanRequestType.WAIVER_MODIFICATION)) {
                if (waiverRequestModel == null) {
                    throw new LoanModificationException("There is no waiver request create for this request", HttpStatus.BAD_REQUEST);
                }

                if (!waiverRequestModel.getStatus().equals(WaiverRequestStatus.APPROVED)) {
                    throw new LoanModificationException("The waiver request for this modification has either been rejected or is still pending", HttpStatus.BAD_REQUEST);
                }
            }


            loanRequestModel.setStatus(LoanStatus.APPROVED);
            loanRequestModel.setApplicationStage(LoanActivityState.APPROVED);
            BigDecimal totalRepaymentAmountForOldLoan = BigDecimal.ZERO;
            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loanRecordToBeModified, true);
            totalRepaymentAmountForOldLoan = loanRecordToBeModified.getPrincipal()
                    .add(loanOutstandingBalanceDto.getTotalFullTermInterest());

            boolean isTenorPeriodChanged = isTenorPeriodChanged(loanRequestModel, loanOutstandingBalanceDto);
//            boolean isTenorValueChanged = isTenorValueChanged(loanRequestModel, loanOutstandingBalanceDto);
            boolean isTenorValueChanged = isTenorValueChanged(loanRequestModel, loanOutstandingBalanceDto);
            boolean isPrincipalChanged = isPrincipalChanged(loanRequestModel, loanOutstandingBalanceDto);
//            boolean isInterestRateChanged = isInterestRateValueChanged(loanRequestModel, loanRecordToBeModified);
            boolean shouldGenerateNewSchedule = atLeastOneLoanTermChanged(loanRequestModel, loanRecordToBeModified, loanOutstandingBalanceDto);
            boolean interestOnlyChange = isInterestOnlyChange(loanRequestModel, loanRecordToBeModified, loanOutstandingBalanceDto);

            //Cache original loan term values
            LoanTermsDto originalLoanTermValues = new LoanTermsDto();
            originalLoanTermValues.setTenorValue(loanRecordToBeModified.getTenorValue());
            originalLoanTermValues.setTenorPeriod(loanRecordToBeModified.getTenorPeriod());
            originalLoanTermValues.setPrincipal(loanRecordToBeModified.getPrincipal());
            originalLoanTermValues.setInterestRate(loanRecordToBeModified.getInterestRate());


            if (loanRequestModel.getDisburseAmount() != null) {
                log.info("Initiating top-up disbursement: Top-up amount = " + loanRequestModel.getDisburseAmount());
                disburseTopUpForLoanModification(loanRequestModel, requestReviewDto,
                        auditMetaInfoDto);
            }

            BeanUtils.copyProperties(loanRequestModel, loanRecordToBeModified, getNullPropertyNames(loanRequestModel));
            loanRecordToBeModified.setStatus(LoanStatus.DISBURSED);

            if (!isTenorPeriodChanged && !isTenorValueChanged) {
                loanRecordToBeModified.setTenorValue(originalLoanTermValues.getTenorValue());
                loanRecordToBeModified.setTenorPeriod(originalLoanTermValues.getTenorPeriod());
            }

            if (!isPrincipalChanged) {
                loanRecordToBeModified.setPrincipal(originalLoanTermValues.getPrincipal());
            }
            loanRecordToBeModified.setIsLoanRecord(true);
            loanRecordToBeModified.setIsLoanRequest(false);
            LoanModel updatedLoanModel = loanRepository.save(loanRecordToBeModified);
            loanRequestRepository.save(loanRequestModel);

//            if (interestOnlyChange) {
//                BigDecimal previousInterestRate = originalLoanTermValues.getInterestRate();
//                log.info("Interest-only loan modification detected for loan ID: {}. " +
//                                "Recalculating schedule interest only. Old rate: {} New rate: {}",
//                        updatedLoanModel.getLoanId(),
//                        previousInterestRate,
//                        updatedLoanModel.getInterestRate());
//                legacyRepaymentSchedule.recalculateInterestForExistingSchedule(updatedLoanModel, previousInterestRate);
//            } else

            if (shouldGenerateNewSchedule) {
                log.info("Generating new repayment schedule for loan modification. Loan ID: {}, Principal : {}",
                        updatedLoanModel.getLoanId(), updatedLoanModel.getPrincipal());

                boolean usePartialLiquidationFeature = false;

                if (!isTenorPeriodChanged && !isTenorValueChanged) {
                    if (loanRequestModel.getRepaymentStartDate() == null) {
                        updatedLoanModel.setRepaymentStartDate(loanOutstandingBalanceDto.getLastDueDate());
                        usePartialLiquidationFeature = true;
                    } else {
                        updatedLoanModel.setRepaymentStartDate(loanRequestModel.getRepaymentStartDate());
                    }
                }

                List<LoanRepaymentScheduleDto> newSchedule = loanRepaymentScheduleService.generateLoanRepaymentSchedule(updatedLoanModel, false, true, usePartialLiquidationFeature, true, BigDecimal.ZERO);

                Collection<LoanRepaymentScheduleModel> repaymentScheduleModelCollection = loanRepaymentScheduleRepository.findByLoanId(loanId);
                LocalDate dueDate = loanDisbursementService.getLongestDueDateForLoanId(repaymentScheduleModelCollection, loanId);
                Optional<LoanModel> loanOptional = loanRepository.findByLoanId(loanId);
                if (loanOptional.isPresent()) {
                    LoanModel loan = loanOptional.get();
                    loan.setLoanMaturityDate(Timestamp.valueOf(dueDate.atStartOfDay()));
                    loanRepository.save(loan);
                }
                log.info("Generated {} repayment schedules for loan ID: {}", newSchedule.size(), updatedLoanModel.getLoanId());
//                commonUtil.updatePastDueRepaymentsStatus(loanOutstandingBalanceDto.getLoanRepaymentSchedule(), LoanRepaymentStatus.RESCHEDULED);

            }

            //Associate collaterals appropriately

            // Retrieve the loan asset list by request ID
            List<LoanAssetModel> loanAssetList = loanAssetRepository.findAllByRequestId(loanRequestModel.getRequestId());

            // Retrieve existing assets and handle modifications

            List<LoanAssetModel> exisitingAssetList = loanAssetRepository
                    .findAllByLoanIdAndIsRequestFalse(loanRecordToBeModified.getLoanId());

            // Process each existing asset and add modified assets to the loan asset list
            for (LoanAssetModel loanAsset : exisitingAssetList) {
                if (loanAsset.getModificationRequestData() != null) {
                    LoanAssetModel modifiedAsset = mapper.readValue(loanAsset.getModificationRequestData(), LoanAssetModel.class);
                    loanAssetList.add(modifiedAsset);
                }
            }

            loanAssetList.forEach(loanAsset -> {
                loanAsset.setIsRequest(false);
                loanAsset.setModificationRequestData(null);
            });

            loanAssetRepository.saveAll(loanAssetList);


            LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanModel, false);
            inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_MODIFICATION_EVENT,
                    true, updatedLoanModel.getLoanId());
            loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(updatedLoanModel, true);
            BigDecimal totalRepaymentAmountForNewLoan = updatedLoanModel.getPrincipal()
                    .add(loanOutstandingBalanceDto.getTotalFullTermInterest());

            if (interestOnlyChange) {
                emailNotificationService.sendInterestRateReviewNotification(originalLoanSnapshot,updatedLoanModel);
            } else {
                emailNotificationService.sendEmailNotificationUponLoanModification(
                        originalLoanSnapshot,
                        updatedLoanModel,
                        totalRepaymentAmountForOldLoan,
                        totalRepaymentAmountForNewLoan
                );
            }
            commonUtil.logLoanActivities(updatedLoanModel.getLoanId(), "APPROVED", "Loan modification reviewed by " + userProfile.getFirstname(), userProfile, "MODIFICATION", loanActivityRepository);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedColumnNode.get("newData")), mapper.writeValueAsString(changedColumnNode.get("oldData")), startTime, "Approval of a loan modification request", "",
                    auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), updatedLoanModel.getLoanAccount(), updatedLoanModel.getPrincipal().toString(),
                    updatedLoanModel.getProductName(), updatedLoanModel.getCustomerNumber(), updatedLoanModel.getAcctNo(), httpServletRequest);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
        } catch (Exception e) {

            log.info("LoanService | IndividualLoanModification : individual loan modification failed: error message ::: {}", e.getMessage(), e);
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        changedColumnNode == null ? "" : mapper.writeValueAsString(changedColumnNode.get("newData")), changedColumnNode == null ? "" : mapper.writeValueAsString(changedColumnNode.get("oldData")), LocalDateTime.now(),
                        "Review loan modification request", "", auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(),
                        loanRecordToBeModified == null ? "" : loanRecordToBeModified.getLoanAccount(), loanRecordToBeModified == null ? "" : loanRecordToBeModified.getPrincipal().toString(),
                        loanRecordToBeModified == null ? "" : loanRecordToBeModified.getProductName(), loanRecordToBeModified == null ? "" : loanRecordToBeModified.getCustomerNumber(), loanRecordToBeModified == null ? "" : loanRecordToBeModified.getAcctNo(), httpServletRequest);
            } catch (Exception ex) {
                log.info("LoanService | ReviewLoanModificationRequest : An exception occurred while posting unsuccessful audit log | error message : {}", ex.getMessage(), ex);
            }

            throw new LoanModificationException("An exception has occurred while modifying a loan: error message: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);

        }

    }

    private boolean isInterestRateValueChanged(LoanRequestModel loanRequestModel,
                                               LoanModel existingLoan) {

        return loanRequestModel.getInterestRate() != null
                && existingLoan.getInterestRate() != null
                && loanRequestModel.getInterestRate().compareTo(existingLoan.getInterestRate()) != 0;
    }

    private boolean isInterestOnlyChange(LoanRequestModel loanRequestModel,
                                         LoanModel existingLoan,
                                         LoanOutstandingBalanceDto loanOutstandingBalanceDto) {

        boolean principalChanged = isPrincipalChanged(loanRequestModel, loanOutstandingBalanceDto);
        boolean tenorPeriodChanged = isTenorPeriodChanged(loanRequestModel, loanOutstandingBalanceDto);
//        boolean tenorValueChanged        = isTenorValueChanged(loanRequestModel, loanOutstandingBalanceDto);
        boolean tenorValueChanged = isTenorValueChanged(loanRequestModel, loanOutstandingBalanceDto);
        boolean repaymentFrequencyChanged = isRepaymentFrequencyChanged(loanRequestModel, existingLoan);
        boolean repaymentPatternChanged = isRepaymentPatternChanged(loanRequestModel, existingLoan);

        boolean interestRateChanged =
                loanRequestModel.getInterestRate() != null
                        && existingLoan.getInterestRate() != null
                        && loanRequestModel.getInterestRate().compareTo(existingLoan.getInterestRate()) != 0;

        return interestRateChanged
                && !principalChanged
                && !tenorPeriodChanged
                && !tenorValueChanged
                && !repaymentFrequencyChanged
                && !repaymentPatternChanged;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoan(UUID loanId, RequestBodyWrapperDto request) {
        ProductResponseDto product = null;
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        try {

            mapper.registerModule(new JavaTimeModule());

            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();

            tokenMap.put("ACCESS_TOKEN", token);
            LoanDto updatedLoan = request.getLoan();
            product = retrieveProductDetails.retrieveProductDetails(updatedLoan.getProductId());
//            BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY, "Bearer " + token);

            BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(request.getLoan().getCustomerId(),
                    "Bearer " + token, CUSTOMER_CATEGORY);
            commonUtil.customerWithinAllowedObligorLimit(request.getLoan(), obligorLimit, true);

            LoanResponseBodyDto loanResponse;
            LoanDto originalLoanDto;
            Optional<LoanRequestModel> existingLoanRequestOptional = loanRequestRepository.findById(loanId);
            Optional<LoanModel> existingLoanOptional = loanRepository.findById(loanId);
            Optional<ConsumedPortfolioModel> consumedPortfolioModel = consumedPortfolioRepo.findByProductIdAndStatus(updatedLoan.getProductId(), "ACTIVE");

            if (existingLoanOptional.isEmpty() && existingLoanRequestOptional.isEmpty()) {
                log.error("LoanService | updateLoan | Loan with Loan Id: {} not found", loanId);
                throw new NotFoundException("Loan with Loan Id: " + loanId + " not found");

            }
            LoanRequestModel existingLoanRequest = new LoanRequestModel();
            LoanModel existingLoan = null;

            if (existingLoanRequestOptional.isPresent()) {
                existingLoanRequest = existingLoanRequestOptional.get();
                // Copy non-null properties from updatedLoan to existingLoan
                BeanUtils.copyProperties(updatedLoan, existingLoanRequest, getNullPropertyNames(updatedLoan));
                // Capture the current state of the existing loan before updates
                originalLoanDto = convertToLoanDto(existingLoanRequest);
            } else {
                existingLoan = existingLoanOptional.get();
                // Copy non-null properties from updatedLoan to existingLoan
                BeanUtils.copyProperties(updatedLoan, existingLoan, getNullPropertyNames(updatedLoan));
                // Capture the current state of the existing loan before updates
                originalLoanDto = convertToLoanDto(existingLoan);
            }
            if (existingLoanRequest != null &&
                    consumedPortfolioModel.isPresent() &&
                    existingLoanRequest.getPrincipal().compareTo(updatedLoan.getPrincipal()) != 0) {

                ConsumedPortfolioModel portfolioModel = consumedPortfolioModel.get();
                BigDecimal updatedConsumedValue = portfolioModel.getConsumedValue()
                        .add(updatedLoan.getPrincipal())
                        .subtract(existingLoanRequest.getPrincipal());

                portfolioModel.setConsumedValue(updatedConsumedValue);

                consumedPortfolioRepo.save(portfolioModel);
            }

            if (updatedLoan.getPrincipal() != null && isPrincipalAmountWithinProductMinAndMax(updatedLoan, product.getResponseData())) {
                if (isLoanTenorWithinProductMinAndMax(updatedLoan, product)) {
                    boolean disbursementStatus = disbursementMethodService.isDisbursementDateRequired(updatedLoan.getDisburseMethod());

                    if ((updatedLoan.getDisburseDate() == null || request.getLoan().getDisburseDate().toString().isEmpty()) && disbursementStatus) {
                        log.error("LoanService | updateLoan | Disbursement option selected requires disbursement date which is not provided!");
                        throw new BadRequestException("Disbursement option selected requires disbursement date which is not provided!");
                    }

                    if (!product.getResponseData().getCurrency().equalsIgnoreCase(request.getLoan().getCurrency())) {
                        log.error("LoanService | updateLoan | The currency of the selected product does not match the provided currency.");
                        throw new BadRequestException("The currency of the selected product does not match the provided currency.");
                    }
                    if (request.getLoan().getIsMoratoriumReq() && request.getLoan().getMoratoriumValue() <= 0) {
                        log.error("LoanService | updateLoan | The moratorium value must be greater than 0.");
                        throw new BadRequestException("The moratorium value must be greater than 0.");
                    }

                    //TODO: Should be removed as soon as Kayode implement the email field on the frontend and begins to send email address(es) for email notifications
                    // This fetches customer's email from customer-management.
                    List<String> notificationEmails = commonUtil.getCustomerNotificationEmailAddresses(request);

                    if (existingLoanRequestOptional.isPresent()) {
                        if (!existingLoanRequest.getApplicationStage().equals(LoanActivityState.APPROVED)) {
                            existingLoanRequest.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                            existingLoanRequest.setLastModifiedById(userProfile.getId());
                            existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
                            existingLoanRequest.setLoanAccount(null);
                            existingLoanRequest.setIsLoanDraft(false);
                            existingLoanRequest.setEmails(mapper.writeValueAsString(notificationEmails));
                            existingLoanRequest.setProductName(product.getResponseData().getName());
                            existingLoanRequest.setLoanTypeId(product.getResponseData().getProductTypeId());
                            existingLoanRequest.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                            existingLoanRequest.setApplicationStage(LoanActivityState.IN_REVIEW);
                            existingLoanRequest.setBaseInterestRate(request.getLoan().getBaseInterestRate() == null ? BigDecimal.ZERO : request.getLoan().getBaseInterestRate());
                            existingLoanRequest.setInterestRateSpread(request.getLoan().getInterestRateSpread() == null ? BigDecimal.ZERO : request.getLoan().getInterestRateSpread());
                            existingLoanRequest.setInterestRateType(request.getLoan().getInterestRateType() == null ? InterestRateTypeEnum.FIXED : request.getLoan().getInterestRateType());
                            if (request.getLoan().getInterestRate().compareTo(BigDecimal.ZERO) <= 0)
                                existingLoanRequest.setInterestRate(computeLoanInterestRate(request.getLoan()));
                        }
                        ObjectNode changedValuesNode = commonUtil.getChangedFieldsV2(originalLoanDto, updatedLoan);
                        String changedValues = mapper.writeValueAsString(changedValuesNode);
                        //                    if (!loanMap.isEmpty()) {
                        //                        existingLoanRequest.setChangedColumns(loanMap.toString());
                        //                        log.info("LoanService | updateLoan | Changed fields: {}", loanMap);
                        //                    }
                        existingLoanRequest.setChangedColumns(changedValues);
                        log.info("LoanService | updateLoan | Changed fields: {}", changedValues);


                        LoanRequestModel updatedRequest = loanRequestRepository.save(existingLoanRequest);
                        if (request.getCharges() != null && !request.getCharges().isEmpty()) {
                            chargeService.updateChargesInBulkByLoanId(request.getCharges(),
                                    existingLoanRequest.getRequestId(), true,
                                    LoanRequestType.RESTRUCTURING.equals(request.getLoan().getLoanRequestType()) ? AccountEventEnum.Restructuring : AccountEventEnum.Disbursement);
                        }
                        loanResponse = commonUtil.getLoanResponseBodyDto(updatedRequest, false);

                        if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                            //remove old records
                            loanAssetRepository.findAllByRequestId(existingLoanRequest.getRequestId())
                                    .forEach(loanAsset -> loanAssetRepository.deleteById(loanAsset.getId()));

                            List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanResponse.getRequestId());
                            loanResponse.setCollaterals(collaterals);
                        }
                        if (request.getAdditionalFacilityDetails() != null) {
                            AdditionalFacilityDetailsModel additionalFacilityUpdate = updateAdditionalDetails(request.getAdditionalFacilityDetails(), additionalFacilityDetailsRepo, existingLoanRequest.getRequestId());
                            loanResponse.setAdditionalFacilityDetails(additionalFacilityUpdate);
                        }
                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedValuesNode.get("newData")), mapper.writeValueAsString(changedValuesNode.get("oldData")), startTime, "update-loan-request", "",
                                "", "", existingLoanRequest.getLoanAccount(), existingLoanRequest.getPrincipal().toString(), existingLoanRequest.getProductName(), existingLoanRequest.getCustomerNumber(), existingLoanRequest.getAcctNo(), httpServletRequest);

                        commonUtil.logLoanActivities(loanId, "MODIFIED", "Individual Loan Request booking updated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
                    } else {
                        if (!existingLoan.getApplicationStage().equals(LoanActivityState.APPROVED)) {
                            existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                            existingLoan.setLastModifiedById(userProfile.getId());
                            existingLoan.setLastModifiedDate(getCurrentTimestamp());
                            existingLoan.setLoanAccount(null);
                            existingLoan.setIsLoanDraft(false);
                            existingLoan.setProductName(product.getResponseData().getName());
                            existingLoan.setLoanTypeId(product.getResponseData().getProductTypeId());
                            existingLoan.setLoanTypeName(product.getResponseData().getProductTypeName().toUpperCase());
                            existingLoan.setApplicationStage(LoanActivityState.IN_REVIEW);
                        }
                        // Log changed fields

                        ObjectNode changedValuesNode = commonUtil.getChangedFieldsV2(originalLoanDto, updatedLoan);
                        String changedValues = mapper.writeValueAsString(changedValuesNode);

                        existingLoan.setChangedColumns(changedValues);
                        log.info("LoanService | updateLoan | Changed fields: {}", changedValues);

                        LoanModel newUpdatedLoan = loanRepository.save(existingLoan);
                        loanResponse = commonUtil.getLoanResponseBodyDto(newUpdatedLoan, false);
                        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedValuesNode.get("newData")), mapper.writeValueAsString(changedValuesNode.get("oldData")), startTime, "update-loan", loanMap.toString(),
                                "", "", loanId.toString(), request.getLoan().getPrincipal().toString(), request.getLoan().getProductId().toString(), request.getLoan().getCustomerId(), request.getLoan().getAcctNo(), httpServletRequest);
                        commonUtil.logLoanActivities(loanId, "MODIFIED", "Individual Loan updated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);
                    }
                    return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

                } else {

                    log.error("LoanService | updateLoan | Loan Request tenor is outside the range of the product minimum and the product maximum.");
                    throw new BadRequestException("Loan Request tenor is outside the range of the product minimum and the product maximum");
                }
            } else {

                log.error("LoanService | updateLoan | Loan Request amount is outside the range of the product minimum and the product maximum.");
                throw new BadRequestException("Loan Request amount is outside the range of the product minimum and the product maximum");
            }
        } catch (Exception e) {

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "update-loan", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(),
                    product == null ? "" : product.getResponseData().getName(), request.getLoan().getCustomerNumber(), request.getLoan().getAcctNo(), httpServletRequest);
            throw e;
        }
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> confirmLoanAction(LoanCheckerRequestDto request) {
        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        String lockKey = "transactionLock:" + request.getRequestId();
        String lockValue = String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()); // Could also be a unique ID to identify the authorizer/thread
        long expireTime = Long.parseLong(propConfigs.getLockExpirationInSeconds()); // lock expiration time (seconds)

        boolean isLocked = acquireLock(lockKey, lockValue, expireTime, TimeUnit.SECONDS, redisTemplate);

        if (isLocked) {
            try {
                log.info(lockValue + " is reviewing this loan request: " + request.getRequestId());

                LoanRequestModel existingLoanRequest = loanRequestRepository.findByRequestIdAndApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreatedDesc(request.getRequestId(), LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, true)
                        .orElseThrow(() -> new NotFoundException("Loan request with Application State[IN_REVIEW] and request Id:" + request.getRequestId() + " not found"));

                if (!existingLoanRequest.getLoanRequestType().equals(LoanRequestType.BOOKING)) {
                    throw new BadRequestException("Loan Request Type is not Booking");
                }

                String branchCode = "HQ";
                if (userProfile != null && userProfile.getBranch_code().size() > 0) {
                    branchCode = extractBranchCode(userProfile.getBranch_code().get(0));
                }
                assert userProfile != null;
                existingLoanRequest.setReviewedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                existingLoanRequest.setReviewedById(userProfile.getId());
                existingLoanRequest.setReviewedDate(getCurrentTimestamp());
                existingLoanRequest.setReviewer(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                existingLoanRequest.setReviewerBranch(branchCode);

                //Set up audit meta info for audit logging
                AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
                auditMetaInfoDto.setCustomerName(existingLoanRequest.getCustomerName());
                auditMetaInfoDto.setAccountNumber(existingLoanRequest.getAcctNo());
                auditMetaInfoDto.setLoanAmount(existingLoanRequest.getPrincipal().toString());
                auditMetaInfoDto.setLoanProductName(existingLoanRequest.getProductName());
                auditMetaInfoDto.setInterestRate(existingLoanRequest.getInterestRate());
                auditMetaInfoDto.setTenorValue(existingLoanRequest.getTenorValue());
                auditMetaInfoDto.setTenorPeriod(existingLoanRequest.getTenorPeriod());

                if (request.getApprovalStatus().equals(LoanActivityState.IN_ISSUE)) {
                    existingLoanRequest.setApplicationStage(LoanActivityState.IN_ISSUE);
                    existingLoanRequest.setStatus(LoanStatus.CLOSED_REJECTED);
                    existingLoanRequest.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                    existingLoanRequest.setLastModifiedById(userProfile.getId());
                    existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
                    LoanRequestModel updatedLoanRequest = loanRequestRepository.save(existingLoanRequest);

                    // Generate & persist in-app notification event and send email notifications to borrower and initiator
                    inAppNotificationService.generateInAppNotificationEvent(NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT,
                            false, existingLoanRequest.getRequestId());
                    emailNotificationService.sendEmailNotificationOnLoanRejectionAction(existingLoanRequest);

                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "", startTime, "Rejection of loan Booking", "",
                            auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), "", updatedLoanRequest.getPrincipal().toString(),
                            updatedLoanRequest.getProductName(), updatedLoanRequest.getCustomerNumber(), updatedLoanRequest.getAcctNo(), httpServletRequest);
                    return new ResponseBodyWrapperDto<>(createResponseStatusDto(), commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false));
                }


                loanResponse = initiateDisbursementAndApproval(existingLoanRequest, request, auditMetaInfoDto);
                systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(auditMetaInfoDto), "", startTime, "New Booking", "",
                        auditMetaInfoDto.getDebitAccountLedgers(), auditMetaInfoDto.getCreditAccountLedgers(), loanResponse.getLoanAccount(), existingLoanRequest.getPrincipal().toString(),
                        existingLoanRequest.getProductName(), existingLoanRequest.getCustomerNumber(), existingLoanRequest.getAcctNo(), httpServletRequest);

            } finally {
                // Release the lock after processing
                releaseLock(lockKey, lockValue, redisTemplate);
            }
        } else {
            log.info(lockValue + " could not acquire the lock for loan request: " + request.getRequestId());
            throw new NotFoundException(lockValue + " could not acquire the lock for loan request: " + request.getRequestId());
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

    }

    public LoanResponseBodyDto initiateDisbursementAndApproval(LoanRequestModel existingLoanRequest,
                                                               LoanCheckerRequestDto request,
                                                               AuditMetaInfoDto auditMetaInfoDto) {
        mapper.registerModule(new JavaTimeModule());
        LoanResponseBodyDto loanResponse;
        LoanRequestModel updatedLoanRequest;
        UUID requestId = existingLoanRequest.getRequestId();
        Collection<LoanTranchModel> disbursements;
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        // check if loan disbursement is set to disbursed on SCHEDULED_DISBURSEMENT_DATE or upon approval
        try {
            if (existingLoanRequest.getInitiateDisbursement() != null && !existingLoanRequest.getInitiateDisbursement()) {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), existingLoanRequest);
                createLoanRecordWithoutDisbursement(updatedLoanRequest);
                loanRequestRepository.save(updatedLoanRequest);
                loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);
                sendLoanApprovalNotification(request, updatedLoanRequest);
                commonUtil.logLoanActivities(requestId, "APPROVED",
                        "Individual loan " + updatedLoanRequest.getLoanRequestType().toString() + " reviewed by " + userProfile.getFirstname(),
                        userProfile, "PERFORMING", loanActivityRepository);

            } else if (shouldDeferApprovalDisbursement(existingLoanRequest)) {
                if (existingLoanRequest.getDisburseDate() != null) {
                    existingLoanRequest.setDisburseDate(Timestamp.valueOf(existingLoanRequest.getDisburseDate().toString()));
                }
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), existingLoanRequest);

                disbursements = commonUtil.approveAndUpdateTranches(updatedLoanRequest);
                updatedLoanRequest.setTranches(disbursements);
                loanRequestRepository.save(updatedLoanRequest);

                loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);
                sendLoanApprovalNotification(request, updatedLoanRequest);
                commonUtil.logLoanActivities(requestId, "APPROVED", "Individual loan booking reviewed by " + userProfile.getFirstname(), userProfile, "DISBURSEMENT", loanActivityRepository);

            } else {
                updatedLoanRequest = changeLoanObjectStatusToApproved(request.getApprovalStatus(), request.getApproverComment(), existingLoanRequest);

                log.info("Updated disbursed date: {}", updatedLoanRequest.getDisburseDate());

                disbursements = commonUtil.approveAndUpdateTranches(updatedLoanRequest);
                disbursements.forEach((disbursement) -> disbursement.setScheduledDisbursementDate(LocalDateTime.now()));
                updatedLoanRequest.setTranches(disbursements);
                updatedLoanRequest.setCreatedById(userProfile.getId());
                updatedLoanRequest.setCreatedBy(userProfile.getFirstname() + " " + userProfile.getLastname());
                sendLoanApprovalNotification(request, updatedLoanRequest);
                if (request.getApprovalStatus().equals(LoanActivityState.APPROVED)) {
                    //implement equity contribution check here.
                    loanDisbursementService.disburseLoanToCustomer(updatedLoanRequest, disbursements, loanMap, auditMetaInfoDto);
                }

                loanResponse = commonUtil.getLoanResponseBodyDto(updatedLoanRequest, false);
                loanResponse.setLoanMaturityDate(Timestamp.valueOf(loanMap.getOrDefault("MaturityDate", null)));
                commonUtil.logLoanActivities(requestId, "DISBURSED", "Individual loan approved and disbursed by " + userProfile.getFirstname(), userProfile, "PERFORMING", loanActivityRepository);
            }

            return loanResponse;
        } catch (Exception exception) {
            log.error("Exception occurred while approving loan request id: {} ", requestId);
            LoanRequestModel loanRequestModel = loanRequestRepository.findById(requestId).get();
            loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
            loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
            loanRequestRepository.save(loanRequestModel);

            throw new InternalErrorException("An error occurred: " + exception.getLocalizedMessage());

        }
    }

    private boolean shouldDeferApprovalDisbursement(LoanRequestModel existingLoanRequest) {
        if (DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE.equals(existingLoanRequest.getDisburseMethod())
                && existingLoanRequest.isTranchedDisbursementEnabled()) {
            return true;
        }

        return disbursementMethodService.isDisbursementDateRequired(existingLoanRequest.getDisburseMethod())
                && existingLoanRequest.getDisburseDate() != null
                && existingLoanRequest.getDisburseDate().compareTo(Timestamp.valueOf(LocalDateTime.now())) > 0;
    }

    private void updateSupportingDocument(List<SupportingDocument> supportingDocuments, DocumentStatus status, String reviewerFullName, UserProfileDto userProfile) {

        //Update supporting document status
        supportingDocuments.forEach(sd -> {
            sd.setStatus(status);
            sd.setUpdatedBy(reviewerFullName);
            sd.setUpdatedById(userProfile.getId());
            sd.setUpdatedAt(LocalDateTime.now());
        });

        supportingDocumentRepository.saveAll(supportingDocuments);
    }

    private void disburseTopUpForLoanModification(LoanRequestModel existingLoanRequest,
                                                  RequestReviewDto request,
                                                  AuditMetaInfoDto auditMetaInfoDto) {

        Collection<LoanTranchModel> disbursements;
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        existingLoanRequest.setCreatedById(userProfile.getId());
        existingLoanRequest.setCreatedBy(userProfile.getFirstname() + " " + userProfile.getLastname());
        if (disbursementMethodService.isDisbursementDateRequired(existingLoanRequest.getDisburseMethod()) &&
                (existingLoanRequest.getDisburseDate()).compareTo(Timestamp.valueOf(LocalDateTime.now())) > 0) {
            existingLoanRequest.setDisburseDate(Timestamp.valueOf(existingLoanRequest.getDisburseDate().toString()));
            existingLoanRequest.setStatus(LoanStatus.APPROVED);
            disbursements = commonUtil.approveAndUpdateTranches(existingLoanRequest);
            existingLoanRequest.setTranches(disbursements);

        } else {

            disbursements = commonUtil.approveAndUpdateTranches(existingLoanRequest);
            disbursements.forEach((disbursement) -> disbursement.setScheduledDisbursementDate(LocalDateTime.now()));
            existingLoanRequest.setTranches(disbursements);

            if (request.getApprovalStatus().equals(LoanRequestReview.APPROVED)) {
                loanDisbursementService.disburseLoanToCustomer(existingLoanRequest, disbursements, loanMap, auditMetaInfoDto);
            }
        }

    }

    private void createLoanRecordWithoutDisbursement(LoanRequestModel loanRequest) {
        LoanModel loanModel = new LoanModel();
        BeanUtils.copyProperties(loanRequest, loanModel);
        loanModel.setStatus(LoanStatus.DISBURSED);
        loanModel.setDateCreated(Timestamp.valueOf(LocalDateTime.now()));
        loanModel.setApplicationStage(LoanActivityState.PERFORMING);
        loanModel.setIsLoanRecord(true);
        LoanModel createdLoan = loanRepository.save(loanModel);
        generateRepaymentSchedule(createdLoan.getLoanId());
        loanRequest.setLoanId(loanModel.getLoanId());
        loanRequest.setRequestStatus(RequestStatusEnum.INACTIVE);
        loanRequest.setLoanMaturityDate(loanModel.getLoanMaturityDate());
    }

    @Async
    protected void generateRepaymentSchedule(UUID loanId) {
        loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanId, false, false, false, false);
    }

    private LoanRequestModel changeLoanObjectStatusToApproved(LoanActivityState loanActivityState, String comment, LoanRequestModel existingLoanRequest) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto user = CommonUtil.getCurrentUserProfile();

        String branchCode = "HQ";
        if (user.getBranch_code() != null && !user.getBranch_code().isEmpty()) {
            branchCode = extractBranchCode(user.getBranch_code().get(0));
        }

        String userFullname = String.format("%s %s", user.getFirstname(), user.getLastname());
        Optional<LoanRestructuring> loanRestructuring = null;
        if (existingLoanRequest.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING)) {
            loanRestructuring = loanRestructuringRepository.findByLoanRequestId(existingLoanRequest.getRequestId());
        }

        existingLoanRequest.setStatus(LoanStatus.CLOSED_REJECTED);
        existingLoanRequest.setLastModifiedBy(userFullname);
        existingLoanRequest.setLastModifiedById(user.getId());
        existingLoanRequest.setLastModifiedDate(getCurrentTimestamp());
        existingLoanRequest.setApplicationStage(loanActivityState);

        if ((!existingLoanRequest.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING) && loanActivityState.equals(LoanActivityState.APPROVED))
                || (existingLoanRequest.getLoanRequestType().equals(LoanRequestType.RESTRUCTURING) && Objects.requireNonNull(loanRestructuring).isPresent() && loanRestructuring.get().getGenerateAccount() != null && loanRestructuring.get().getGenerateAccount())) {
            String loanAccountNumber = generateUniqueLoanAccountNumber(existingLoanRequest, loanRequestRepository);

            List<LoanAssetModel> assets = loanAssetRepository.findAllByRequestId(existingLoanRequest.getRequestId());

            String accessToken = CommonUtil.getCurrentUserToken();

            assets.stream()
                    .filter(LoanAssetModel::getIsCashCollateral)
                    .forEach(cashAsset -> lockInvestmentFunds(cashAsset, accessToken));

            existingLoanRequest.setStatus(LoanStatus.APPROVED);
            existingLoanRequest.setReviewedBy(userFullname);
            existingLoanRequest.setReviewedById(user.getId());
            existingLoanRequest.setReviewedDate(getCurrentTimestamp());
            existingLoanRequest.setReviewerBranch(branchCode);
            existingLoanRequest.setReviewerComment(comment);
//            existingLoanRequest.setDisburseDate(Timestamp.valueOf(LocalDateTime.now()));

//            if (!existingLoanRequest.isPlacement()) {
            existingLoanRequest.setLoanAccount(loanAccountNumber);

            AccountOpeningRequestDto accountOpeningRequestDto = commonUtil.formulateAccountOpeningRequest(existingLoanRequest, propConfigs);
            try {
                log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Request: {}", mapper.writeValueAsString(accountOpeningRequestDto));
                AccountOpeningResponseDto accountOpeningResponse = accountOpeningClient.openInternalAccount(accountOpeningRequestDto, accessToken).getBody();
                log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Request: {}", mapper.writeValueAsString(accountOpeningRequestDto));

                log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Response: {}", mapper.writeValueAsString(accountOpeningResponse));
            } catch (Exception exception) {
                log.error("LoanService | confirmAction | changeLoanObjectStatusToApproved | InternalAccountOpening | Exception: {}", exception.getLocalizedMessage());
                throw new InternalErrorException("Error occurred: " + exception.getLocalizedMessage());
            }
//            }
        }

        return existingLoanRequest;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> deleteLoan(UUID loanId) {
        mapper.registerModule(new JavaTimeModule());
        LoanRequestModel existingLoan = loanRequestRepository.findByRequestIdAndRequestStatus(loanId, RequestStatusEnum.ACTIVE)
                .stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Loan Request with loan id: " + loanId + " not found"));

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        if (!existingLoan.getCreatedById().equals(userProfile.getId())) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "delete-loan", loanMap.toString(),
                    "", "", existingLoan.getLoanAccount(), existingLoan.getPrincipal().toString(), existingLoan.getProductName(), existingLoan.getCustomerName(), existingLoan.getAcctNo(), httpServletRequest);
            throw new BadRequestException("Deletion denied! You cannot delete a loan that you did not initiate.");
        }

        LoanRequestType requestType = existingLoan.getLoanRequestType();
        if (requestType == LoanRequestType.FULL_LIQUIDATION || requestType == LoanRequestType.PARTIAL_LIQUIDATION ||
                requestType == LoanRequestType.OVERDRAW_LIQUIDATION) {
            List<LoanLiquidationModel> liquidations = loanLiquidationRepository
                    .findAllByLoanRequestIdAndLiquidationEventAndLiquidationStatusNative(
                            loanId, requestType.name(), LiquidationStatus.PENDING_APPROVAL.name());

            log.info("liquidation request from db before update: {}", objectMapper.writeValueAsString(liquidations));

            LoanLiquidationModel targetLiquidation = liquidations.stream().findFirst()
                    .orElseThrow(() -> new BadRequestException(
                            "Cannot delete. No pending liquidation request found for this loan."));

            targetLiquidation.setStatus(LiquidationStatus.WITHDRAW_DELETED);
            targetLiquidation.setReviewedBy(userProfile.getUsername());
            targetLiquidation.setDateReviewed(LocalDateTime.now());
            loanLiquidationRepository.save(targetLiquidation);
            log.info("liquidation from db after update: {}", objectMapper.writeValueAsString(targetLiquidation));
        }

        existingLoan.setRequestStatus(RequestStatusEnum.INACTIVE);
        existingLoan.setDeleteBy(userProfile.getUsername());
        existingLoan.setDeletedById(userProfile.getId());
        existingLoan.setDeletedDate(getCurrentTimestamp());
        existingLoan.setApplicationStage(LoanActivityState.DELETED);
        existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        existingLoan.setLastModifiedById(userProfile.getId());
        existingLoan.setLastModifiedDate(getCurrentTimestamp());
        existingLoan.setIsLoanRequest(true);
        existingLoan.setIsLoanRecord(false);

        loanRequestRepository.save(existingLoan);

        updateConsumedPortfolioLimit(modelMapper.map(existingLoan, LoanDto.class), consumedPortfolioRepo);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "delete-loan", loanMap.toString(),
                "", "", existingLoan.getLoanAccount(), existingLoan.getPrincipal().toString(), existingLoan.getProductName(), existingLoan.getCustomerNumber(), existingLoan.getAcctNo(), httpServletRequest);

        commonUtil.logLoanActivities(loanId, "DELETED", "Individual loan booking deleted by " + userProfile.getFirstname(), userProfile, "", loanActivityRepository);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), null);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrieveLoanByLoanId(UUID loanId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

        LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(existingLoan, false);
        LoanRepaymentDto loanRepayment = loanOutstandingBalanceCalculator.formulateLoanRepaymentsDto(existingLoan);
        loanResponse.setLoanRepayments(loanRepayment);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", "",
                "", "", existingLoan.getLoanAccount(), existingLoan.getPrincipal().toString(), existingLoan.getProductName(), existingLoan.getCustomerNumber(), existingLoan.getAcctNo(), httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> retrieveLoanRequestByRequestId(UUID requestId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel loanRequestModel = loanRequestRepository.findByRequestId(requestId)
                .stream().findFirst()
                .orElseThrow(
                        () -> new NotFoundException("request with request id: " + requestId + " not found"));

        LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(loanRequestModel, false);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> retrieveLoanByProductId(UUID productId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> existingLoan = loanRepository.findByProductIdAndRequestStatusOrderByDateCreatedDesc(productId, RequestStatusEnum.ACTIVE)
                .stream().map(model -> {
                    LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(model, false);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", "",
                            "", "", model.getLoanAccount(), model.getPrincipal().toString(), model.getProductName(), model.getCustomerNumber(), model.getAcctNo(), httpServletRequest);

                    return loanResponse;
                }).toList();


        if (existingLoan.isEmpty()) {
            throw new NotFoundException("Loan with product id: " + productId + " not found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoan);
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> createLoanDraft(RequestBodyWrapperDraftDto request) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanRequestModel draftLoan = toDraftEntity(request.getLoan());

        try {
            if (request.getLoan() != null && request.getLoan().getProductId() != null && !request.getLoan().getProductId().toString().isEmpty()) {

                ProductResponseDto product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());
//                BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY, "Bearer " + token);
                BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(request.getLoan().getCustomerId(),
                        "Bearer " + token, CUSTOMER_CATEGORY);

                RequestBodyWrapperDto requestDto = new RequestBodyWrapperDto();
                BeanUtils.copyProperties(request, requestDto);

                requestDto.setLoan(commonUtil.toLoanDto(request.getLoan()));

                commonUtil.customerWithinAllowedObligorLimit(requestDto.getLoan(), obligorLimit, true);

                draftLoan.setProductName(product.getResponseData().getName());
            }

            draftLoan.setApplicationStage(LoanActivityState.DRAFT);
            commonUtil.updateGateKeeperFields(userProfile, draftLoan);

            draftLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
            draftLoan.setIsLoanDraft(true);
            draftLoan.setIsLoanRequest(true);
            draftLoan.setLoanTypeName(LoanTypesEnum.INDIVIDUAL.name());
            draftLoan.setStaff(userProfile.getIs_staff());
            draftLoan.setSuperUser(userProfile.getIs_superuser());
            draftLoan.setLoanAccount(null);

            draftLoan.setTransactionSubSource(4);
            draftLoan.setCustomerId(request.getLoan().getCustomerId());

            log.info("Customer id: {}", request.getLoan().getCustomerId());

            LoanRequestModel draft = loanRequestRepository.save(draftLoan);
            LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(draft, false);

            if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), draft.getRequestId());
                loanResponse.setCollaterals(collaterals);
            }

            if (request.getAdditionalFacilityDetails() != null) {
                AdditionalFacilityDetailsModel facilityDetailsModel = commonUtil.associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), draft.getRequestId());
                loanResponse.setAdditionalFacilityDetails(facilityDetailsModel);
            }

            commonUtil.logLoanActivities(draft.getRequestId(), "INITIATED", "Individual loan draft initiated by " + userProfile.getFirstname(), userProfile, "UPDATE", loanActivityRepository);
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "New Booking-draft", "",
                    "", "", draft.getLoanAccount(), request.getLoan().getPrincipal().toString(), draftLoan.getProductName(), "", request.getLoan().getAcctNo(), httpServletRequest);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "New Booking-draft", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), request.getLoan().getProductId() != null ? request.getLoan().getProductId().toString() : "", "", request.getLoan().getAcctNo(), httpServletRequest);
            throw new InternalErrorException("Oops! Something went wrong. Contact the system administrator. Error: " + e.getMessage());
        }
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<LoanResponseBodyDto> updateLoanDraft(UUID loanId, RequestBodyWrapperDraftDto request) {
        ProductResponseDto product;
        mapper.registerModule(new JavaTimeModule());

        Optional<LoanRequestModel> existingLoanOptional = loanRequestRepository.findByRequestIdAndRequestStatus(loanId, RequestStatusEnum.ACTIVE)
                .stream().findFirst();
        if (existingLoanOptional.isEmpty()) {
            throw new NotFoundException("Loan with Loan Id:" + loanId + " not found");
        }
        LoanRequestModel existingLoan = existingLoanOptional.get();
        LoanRequestModel originalRecord = existingLoan;

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        try {
            //product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());

//            BigDecimal obligorLimit = retrieveProductDetails.retrieveGlobalObligorLimit(CUSTOMER_CATEGORY, "Bearer " + token);
            BigDecimal obligorLimit = commonUtil.determineApplicableObligorLimit(request.getLoan().getCustomerId(),
                    "Bearer " + token, CUSTOMER_CATEGORY);

            RequestBodyWrapperDto requestDto = mapper.convertValue(request, RequestBodyWrapperDto.class);

            commonUtil.customerWithinAllowedObligorLimit(requestDto.getLoan(), obligorLimit, true);

            LoanDto updatedLoanDto = mapper.convertValue(requestDto.getLoan(), LoanDto.class);

            // Capture the current state of the existing loan before updates
            LoanDto originalLoanDto = convertToLoanDto(existingLoan);

            LoanDraftDto updatedLoanDraft = request.getLoan();
            if (request.getLoan() != null && request.getLoan().getProductId() != null) {
                product = retrieveProductDetails.retrieveProductDetails(request.getLoan().getProductId());

                existingLoan.setProductName(product.getResponseData().getName());
            }
            // Copy non-null properties from updatedLoan to existingLoan
            assert updatedLoanDraft != null;
            BeanUtils.copyProperties(updatedLoanDraft, existingLoan, getNullPropertyNames(updatedLoanDraft));

            existingLoan.setApplicationStage(LoanActivityState.DRAFT);
            existingLoan.setLoanTypeName(LoanTypesEnum.INDIVIDUAL.name());

            existingLoan.setLastModifiedDate(getCurrentTimestamp());
            existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
            existingLoan.setLastModifiedById(userProfile.getId());
            existingLoan.setStaff(userProfile.getIs_staff());
            existingLoan.setSuperUser(userProfile.getIs_superuser());

            existingLoan.setRequestStatus(RequestStatusEnum.ACTIVE);
            existingLoan.setIsLoanDraft(true);
            existingLoan.setIsLoanRequest(true);

            LoanResponseBodyDto loanResponse;

            existingLoan.setLoanAccount(null);

            // Log changed fields
            JsonNode changedValuesNode = commonUtil.getChangedFieldsV2(originalLoanDto, updatedLoanDto);
            String changedFields = mapper.writeValueAsString(changedValuesNode);
            existingLoan.setChangedColumns(changedFields);
            log.info("LoanService | updateLoan | Changed fields: {}", changedFields);

            LoanRequestModel draft = loanRequestRepository.save(existingLoan);
            loanResponse = commonUtil.getLoanResponseBodyDto(draft, false);

            if (request.getCollaterals() != null && !request.getCollaterals().isEmpty()) {
                //remove old resources
                loanAssetRepository.findAllByRequestId(draft.getRequestId())
                        .forEach(loanAsset -> loanAssetRepository.deleteById(loanAsset.getId()));

                //create new resources
                List<LoanAssetModel> collaterals = associateCollateralsWithLoan(request.getCollaterals(), loanResponse.getRequestId());
                loanResponse.setCollaterals(collaterals);
            }

            if (request.getAdditionalFacilityDetails() != null) {
                AdditionalFacilityDetailsModel facilityDetailsModel = commonUtil.associateAdditionalDetailsToLoan(request.getAdditionalFacilityDetails(), draft.getRequestId());
                loanResponse.setAdditionalFacilityDetails(facilityDetailsModel);
            }

            commonUtil.logLoanActivities(draft.getRequestId(), "MODIFIED", "Individual loan draft updated by " + userProfile.getFirstname(), userProfile, "REVIEW", loanActivityRepository);

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(changedValuesNode.get("newData")), mapper.writeValueAsString(changedValuesNode.get("oldData")), startTime, "update-loan-draft", "",
                    "", "", "", request.getLoan().getPrincipal().toString(), loanResponse.getProductName(), "", request.getLoan().getAcctNo(), httpServletRequest);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);

        } catch (Exception e) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "update-loan-draft", loanMap.toString(),
                    "", "", "", request.getLoan().getPrincipal().toString(), "", "", request.getLoan().getAcctNo(), httpServletRequest);
            log.info("LoanService | updateLoanDraft | Exception: " + e.getMessage());
            throw new InternalErrorException("Oops! Something went wrong. Please contact the system administrator: " + e.getLocalizedMessage());
        }
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> fetchAllLoanDrafts() {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> existingLoanDraft = loanRepository.findByIsLoanDraftAndRequestStatus(true, RequestStatusEnum.ACTIVE).stream()
                .map(loanDraft -> {
                    LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(loanDraft, false);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View-drafts", loanMap.toString(),
                            "", "", loanResponse.getLoanAccount(), loanDraft.getPrincipal().toString(), loanDraft.getProductName(), "", loanDraft.getAcctNo(), httpServletRequest);

                    return loanResponse;
                }).collect(Collectors.toList());
        if (existingLoanDraft.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "View-drafts", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("No loan draft found");
        }

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), existingLoanDraft);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> filterLoans(UUID loanId, UUID product) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> loanList = new ArrayList<>();
        loanRepository.findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(product, loanId, RequestStatusEnum.ACTIVE).forEach(existingLoan -> {
            LoanResponseBodyDto loanResponseBodyDto = commonUtil.getLoanResponseBodyDto(existingLoan, false);
            loanList.add(loanResponseBodyDto);
        });
        if (loanList.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "Filter loans", "",
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("There are no loans for the productId or loanId provided");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "Filter loans", "",
                "", "", "", "", "", "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanList);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> getAllLoans(Pageable pageable, Boolean isLoanRecord) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loanBody;
        if (isLoanRecord)
            loanBody = loanRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                    .map(loan -> commonUtil.getLoanResponseBodyDto(loan, false));
        else
            loanBody = loanRequestRepository.findAllByRequestStatus(pageable, RequestStatusEnum.ACTIVE)
                    .map(loan -> commonUtil.getLoanResponseBodyDto(mapper.convertValue(loan, LoanModel.class), false));

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View all loans", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanResponseBodyDto>> findLoanDraftByUserId(UUID userId) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        List<LoanResponseBodyDto> loans = new ArrayList<>();
        loanRepository.findByCreatedByIdAndApplicationStageAndRequestStatusOrderByDateCreatedDesc(userId, LoanActivityState.DRAFT, RequestStatusEnum.ACTIVE).forEach(loanModel -> {
            LoanResponseBodyDto loanResponseBodyDto = commonUtil.getLoanResponseBodyDto(loanModel, false);
            loans.add(loanResponseBodyDto);
        });
        if (loans.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);
            throw new NotFoundException("No loan drafts for user: " + userId + " found");
        }
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> listAllPendingLoans(Pageable pageable) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        mapper.registerModule(new JavaTimeModule());

        Page<LoanResponseBodyDto> loans = loanRepository.findByApplicationStageAndRequestStatusOrderByDateCreatedDesc(LoanActivityState.IN_REVIEW, RequestStatusEnum.ACTIVE, pageable)
                .map(loan -> commonUtil.getLoanResponseBodyDto(loan, false));

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                "", "", "", "", "", "", "", httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loans);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> filterByLoanStatus(LoanActivityState loanStatus, Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanResponseBodyDto> loanBody = loanRepository.findAllByApplicationStageAndRequestStatusAndIsLoanRequestOrderByDateCreated(loanStatus, RequestStatusEnum.ACTIVE, true, pageable)
                .map(model -> {
                    LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(model, false);
                    systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                            "", "", "", "", "", "", "", httpServletRequest);

                    return loanResponse;
                });
        if (loanBody.isEmpty()) {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);

            throw new NotFoundException("No loan record(s) with status: " + loanStatus + " found");
        }
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanBody);
    }

    public ResponseBodyWrapperDto<List<LoanActivityState>> fetchAllLoanStatuses() {
        mapper.registerModule(new JavaTimeModule());
        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), Arrays.asList(LoanActivityState.values()));
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchActiveLoansTiedToAnAccountNumber(String accountNumber, Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        //Fetch Active loans tied to a customer account number
        List<LoanStatus> loanStatuses = List.of(LoanStatus.APPROVED, LoanStatus.DISBURSED);
        List<LoanActivityState> loanActivityStates = List.of(LoanActivityState.APPROVED, LoanActivityState.NON_PERFORMING, LoanActivityState.PERFORMING);

        Page<LoanModel> loanModels = loanRepository.findAllByAcctNoAndStatusInAndRequestStatusAndApplicationStageIn(accountNumber,
                loanStatuses, RequestStatusEnum.ACTIVE, loanActivityStates, pageable);

        Page<LoanResponseBodyDto> loanDtoPage = loanModels.map(model -> {
            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(CommonUtil.convertModelToDto(model));
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", model.getLoanAccount(), model.getPrincipal().toString(), model.getProductName(), model.getCustomerName(), model.getAcctNo(), httpServletRequest);

            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> fetchLoansTiedToALoanAccountNumber(String loanAccountNumber) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        //Fetch  loans tied to a loan account number

        LoanModel loanModel = loanRepository.findByLoanAccount(loanAccountNumber)
                .orElseThrow(() -> new NotFoundException("No loan record with loan account number: " + loanAccountNumber + " found"));

        LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
        loanResponse.setLoan(CommonUtil.convertModelToDto(loanModel));
        loanResponse.setLoanAccount(loanModel.getLoanAccount());
        loanResponse.setLoanId(loanModel.getLoanId());
        loanResponse.setLoanStatus(loanModel.getApplicationStage());
        loanResponse.setProductName(loanModel.getProductName());
        loanResponse.setUpdatedOn(loanModel.getLastModifiedDate());
        loanResponse.setLoanRequestType(loanModel.getLoanRequestType());
        loanResponse.setLoanTypeName(loanModel.getLoanTypeName());
        loanResponse.setIsRecord(true);
        loanResponse.setReviewedBy(loanModel.getReviewedBy());
        loanResponse.setReviewedOn(loanModel.getReviewedDate());

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                "", "", loanModel.getLoanAccount(), loanModel.getPrincipal().toString(), loanModel.getProductName(), loanModel.getCustomerNumber(), loanModel.getAccountId(), httpServletRequest);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseBodyWrapperDto<Page<LoanResponseBodyDto>> fetchLoansTiedToACustomerId(String customerId, Pageable pageable,
                                                                                         LoanFetchType fetchType) {
        mapper.registerModule(new JavaTimeModule());
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        Page<LoanModel> loanModels;
        if (fetchType.equals(LoanFetchType.ACTIVE)) {

            //Fetch Active loans tied to a customer account number
            List<LoanStatus> loanStatuses = List.of(LoanStatus.DISBURSED);
            List<LoanActivityState> loanActivityStates = List.of(LoanActivityState.APPROVED, LoanActivityState.NON_PERFORMING, LoanActivityState.PERFORMING);
            loanModels = loanRepository.findAllByCustomerIdAndStatusInAndRequestStatusAndApplicationStageIn(customerId,
                    loanStatuses, RequestStatusEnum.ACTIVE, loanActivityStates, pageable);
        } else {
            loanModels = loanRepository.findAllByCustomerId(customerId, pageable);
        }

        Page<LoanResponseBodyDto> loanDtoPage = loanModels.map(model -> {

            LoanRepaymentDto loanRepaymentDto = loanOutstandingBalanceCalculator.formulateLoanRepaymentsDto(model);

            LoanResponseBodyDto loanResponse = new LoanResponseBodyDto();
            loanResponse.setLoan(CommonUtil.convertModelToDto(model));
            loanResponse.setLoanRepayments(loanRepaymentDto);
            loanResponse.setLoanAccount(model.getLoanAccount());
            loanResponse.setLoanId(model.getLoanId());
            loanResponse.setLoanStatus(model.getApplicationStage());
            loanResponse.setProductName(model.getProductName());
            loanResponse.setUpdatedOn(model.getLastModifiedDate());
            loanResponse.setCreatedOn(model.getDateCreated());

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "View", loanMap.toString(),
                    "", "", model.getLoanAccount(), model.getPrincipal().toString(), model.getProductName(), model.getCustomerNumber(), model.getAcctNo(), httpServletRequest);

            return loanResponse;
        });

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanDtoPage);
    }

    public ResponseBodyWrapperDto<List<LoanSuggestionDto>> fetchLoanSuggestionByLoanAccountOrAccountNumber(String loanAccountOrAccountNumber, Boolean isLoanRecord) {
        mapper.registerModule(new JavaTimeModule());
        List<LoanSuggestionDto> loanSuggestions;
        if (isLoanRecord)
            loanSuggestions = loanRepository.findAllByAcctNoOrLoanAccount(loanAccountOrAccountNumber.trim().toLowerCase());
        else
            loanSuggestions = loanRequestRepository.findAllByAcctNoOrLoanAccount(loanAccountOrAccountNumber.trim().toLowerCase());

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanSuggestions);
    }

    public Optional<LoanModel> getLoanByLoanIdIfPresent(UUID loanId) {
        return loanRepository.findByLoanId(loanId);
    }

    public ResponseBodyWrapperDto<LoanResponseBodyDto> routingLoans(RequestBodyWrapperLoanRoutingDto request, UUID loanId) {
        mapper.registerModule(new JavaTimeModule());
        LoanModel existingLoan = loanRepository.findById(loanId).orElseThrow(
                () -> new NotFoundException("Loan with loan id: " + loanId + " not found"));

        String branch = "HQ";
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        if (userProfile != null && userProfile.getBranch_code().size() > 0) {
            branch = extractBranchCode(userProfile.getBranch_code().get(0));
        }
        existingLoan.setIsLoanRequest(true);
        existingLoan.setReviewerBranch(branch);
        assert userProfile != null;
        existingLoan.setCreatedBy(userProfile.getEmail());
        existingLoan.setReviewedDate(getCurrentTimestamp());
        existingLoan.setReviewerComment(request.getRoutingComment());
        existingLoan.setLastModifiedById(userProfile.getId());
        existingLoan.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        existingLoan.setLastModifiedDate(getCurrentTimestamp());

        existingLoan.setApplicationStage(request.getApprovalCode());

        LoanModel reroutedLoan = loanRepository.save(existingLoan);

        LoanResponseBodyDto loanResponse = commonUtil.getLoanResponseBodyDto(reroutedLoan, false);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "routing-loans", "",
                "", "", existingLoan.getLoanAccount(), existingLoan.getPrincipal().toString(), existingLoan.getProductName(), existingLoan.getCustomerNumber(), existingLoan.getAcctNo(), httpServletRequest);

        logLoanRoutingActivities(loanId, "Individual loan booking routed by " + userProfile.getUsername(), userProfile);

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanResponse);
    }

    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    private Throwable getRootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    @Async
    protected void logLoanRoutingActivities(UUID loanId, String method, UserProfileDto user) {
        assert user != null;
        loanActivityModel.setCreatedBy(user.getEmail());
        loanActivityModel.setLoanId(loanId);
        loanActivityModel.setDateCreated(getCurrentTimestamp());
        loanActivityModel.setAction("IN ISSUE");
        loanActivityModel.setCreatedById(user.getId());
        loanActivityModel.setLastModifiedDate(getCurrentTimestamp());
        loanActivityModel.setCommentText(method);
        loanActivityModel.setTenantId(user.getTenant_id());

        loanActivityRepository.save(loanActivityModel);
    }

    private Timestamp getCurrentTimestamp() {
        LocalDateTime localDateTime = LocalDateTime.now();

        return Timestamp.valueOf(localDateTime);
    }

    private boolean isBetween(BigDecimal value, BigDecimal minValue, BigDecimal maxValue) {
        return value.compareTo(minValue) >= 0 && value.compareTo(maxValue) <= 0;
    }

    private boolean isLoanTenorWithinProductMinAndMax(LoanDto loan, ProductResponseDto product) {

        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());

        return CommonUtil.isLoanTenorWithinRange(
                BigDecimal.valueOf(loan.getTenorValue()),
                loan.getTenorPeriod(),
                BigDecimal.valueOf(product.getResponseData().getMinLoanTenure()),
                product.getResponseData().getMinLoanTenurePeriod(),
                BigDecimal.valueOf(product.getResponseData().getMaxLoanTenure()),
                product.getResponseData().getMaxLoanTenurePeriod(),
                isActual360);
    }

    private boolean isPrincipalAmountWithinProductMinAndMax(LoanDto updatedLoan, ProductResponseDto.ProductDataDto productModel) {
        return isBetween(updatedLoan.getPrincipal(), productModel.getMinLoanPrincipal(), productModel.getMaxLoanPrincipal());
    }

    // Helper method to get null property names
    private String[] getNullPropertyNames(Object source) {
        final BeanWrapper src = new BeanWrapperImpl(source);
        java.beans.PropertyDescriptor[] pds = src.getPropertyDescriptors();

        Set<String> emptyNames = new HashSet<>();
        for (java.beans.PropertyDescriptor pd : pds) {
            Object srcValue = src.getPropertyValue(pd.getName());
            if (srcValue == null) emptyNames.add(pd.getName());
        }

        String[] result = new String[emptyNames.size()];
        return emptyNames.toArray(result);
    }

    public LoanRequestModel toDraftEntity(LoanDraftDto loanDraftDto) {
        ModelMapper modelMapper = ModelMapperUtil.getModelMapper();
        return modelMapper.map(loanDraftDto, LoanRequestModel.class);
    }

    /**
     * Gets an early date by specified period and periodType
     *
     * @param periodType - possible value can be of days, months, weeks, or years
     * @param period
     * @return
     */
    public String getStartDate(int period, String periodType) {

        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("YYYY-MM-dd");
        LocalDate startDate = null;
        LocalDate today = LocalDate.now();

        switch (periodType.toLowerCase()) {
            case "day(s)" -> startDate = today.minusDays(period);
            case "week(s)" -> startDate = today.minusWeeks(period);
            case "month(s)" -> startDate = today.minusMonths(period);
            case "year(s)" -> startDate = today.minusYears(period);
        }

        if (startDate == null) {
            throw new BadRequestException("Valid Earn Period(e.g Days, Weeks, Months, or Years) must be specified in Eligibility Criteria section for loan booking to succeed.");
        }
        return dateTimeFormatter.format(startDate);
    }

    private boolean atLeastOneLoanTermChanged(LoanRequestModel loanRequestModel, LoanModel existingLoan) {
        boolean principalChanged = loanRequestModel.getPrincipal() != null &&
                existingLoan.getPrincipal() != null &&
                loanRequestModel.getPrincipal().compareTo(existingLoan.getPrincipal()) != 0;

        boolean tenorPeriodChanged = !Objects.equals(loanRequestModel.getTenorPeriod(), existingLoan.getTenorPeriod());
        boolean tenorValueChanged = !Objects.equals(loanRequestModel.getTenorValue(), existingLoan.getTenorValue());

        boolean interestRateChanged = loanRequestModel.getInterestRate() != null &&
                existingLoan.getInterestRate() != null &&
                loanRequestModel.getInterestRate().compareTo(existingLoan.getInterestRate()) != 0;
        boolean repaymentStartDateChanged = loanRequestModel.getRepaymentStartDate() != null;

        return principalChanged || tenorPeriodChanged || tenorValueChanged || interestRateChanged || repaymentStartDateChanged;
    }

    private boolean atLeastOneLoanTermChanged(LoanRequestModel loanRequestModel, LoanModel existingLoan, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        boolean principalChanged = isPrincipalChanged(loanRequestModel, loanOutstandingBalanceDto);

        boolean tenorPeriodChanged = isTenorPeriodChanged(loanRequestModel, loanOutstandingBalanceDto);

//        boolean tenorValueChanged = isTenorValueChanged(loanRequestModel, loanOutstandingBalanceDto);
        boolean tenorValueChanged = isTenorValueChanged(loanRequestModel, loanOutstandingBalanceDto);

        boolean interestRateChanged = loanRequestModel.getInterestRate() != null &&
                existingLoan.getInterestRate() != null &&
                loanRequestModel.getInterestRate().compareTo(existingLoan.getInterestRate()) != 0;

        boolean repaymentFrequencyChanged = isRepaymentFrequencyChanged(loanRequestModel, existingLoan);
        boolean repaymentPatternChanged = isRepaymentPatternChanged(loanRequestModel, existingLoan);

//        boolean repaymentStartDateChanged = loanRequestModel.getRepaymentStartDate() != null;

        return principalChanged || tenorPeriodChanged || tenorValueChanged ||
                interestRateChanged || repaymentFrequencyChanged || repaymentPatternChanged;
    }

    private boolean isTenorPeriodChanged(LoanRequestModel request, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        return !Objects.equals(request.getTenorPeriod(), LoanTenorPeriod.DAYS);
    }

    private boolean isTenorValueChanged(LoanRequestModel request, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        return !Objects.equals(request.getTenorValue(), loanOutstandingBalanceDto.getRemainingTenorCountInDays());
    }

    private boolean isRepaymentFrequencyChanged(LoanRequestModel loanRequestModel, LoanModel existingLoan) {
        if (loanRequestModel.getRepaymentFrequency() == null || existingLoan.getRepaymentFrequency() == null) {
            return false;
        }
        return !Objects.equals(loanRequestModel.getRepaymentFrequency(), existingLoan.getRepaymentFrequency());
    }

    private boolean isRepaymentPatternChanged(LoanRequestModel loanRequestModel, LoanModel existingLoan) {
        if (loanRequestModel.getRepaymentPattern() == null || existingLoan.getRepaymentPattern() == null) {
            return false;
        }
        return !Objects.equals(loanRequestModel.getRepaymentPattern(), existingLoan.getRepaymentPattern());
    }

    private boolean isPrincipalChanged(LoanRequestModel loanRequestModel, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        return loanRequestModel.getPrincipal() != null &&
                loanOutstandingBalanceDto.getTotalPrincipalOwed() != null &&
                loanRequestModel.getPrincipal().compareTo(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()) != 0;
    }

    private void buildAndStoreWaiverRequest(UUID loanId, UUID requestId, UserProfileDto userProfile, LoanModificationRequest request) {
        WaiverRequestModel waiverRequestModel = new WaiverRequestModel();
        waiverRequestModel.setRequestId(requestId);
        waiverRequestModel.setLoanId(loanId);
        waiverRequestModel.setNewInterestRate(request.getWaiverRequest().getNewInterestRate());
        waiverRequestModel.setNewPrincipal(request.getWaiverRequest().getNewPrincipal());
        waiverRequestModel.setNewTenor(request.getWaiverRequest().getNewTenor());
        waiverRequestModel.setReason(request.getWaiverRequest().getReason());
        waiverRequestModel.setCreatedAt(LocalDateTime.now());
        waiverRequestModel.setCreatedBy(String.format(userProfile.getFirstname() + " " + userProfile.getLastname()));
        waiverRequestModel.setCreatedById(userProfile.getId());
        waiverRequestModel.setStatus(WaiverRequestStatus.PENDING_APPROVAL);
        waiverRequestRepository.save(waiverRequestModel);


    }

    private void insertLoanAccountForPlacementType(LoanRequestModel loanRequestModel, ProductResponseDto product) {
        if (product != null && product.getResponseData() != null) {
            List<AccountingEntryDto> accountingEntries = product.getResponseData().getAccountingEntries();

            if (accountingEntries != null) {
                Optional<String> accountNumber = accountingEntries.stream()
                        .filter(entry -> entry.getAccountEvent() == AccountEventEnum.Disbursement)
                        .flatMap(entry -> entry.getAccountingEntryLedgers().stream())
                        .map(AccountingEntryDto.Ledger::getAccountNumber)
                        .findFirst();

                accountNumber.ifPresent(loanRequestModel::setLoanAccount);
            }
        }

    }

    private void validateCustomerAndProductDetails(LoanDto loanDto, LoanModel loanModel) {
        if (!loanDto.getCustomerName().equals(loanModel.getCustomerName())) {
            throw new LoanModificationException("Customer name cannot be modified.", HttpStatus.BAD_REQUEST);
        }
        if (!loanDto.getCustomerId().equals(loanModel.getCustomerId())) {
            throw new LoanModificationException("Customer ID cannot be modified.", HttpStatus.BAD_REQUEST);
        }
        if (!loanDto.getAcctNo().equals(loanModel.getAcctNo())) {
            throw new LoanModificationException("Account number cannot be modified.", HttpStatus.BAD_REQUEST);
        }
        if (!loanDto.getBvn().equals(loanModel.getBvn())) {
            throw new LoanModificationException("BVN cannot be modified.", HttpStatus.BAD_REQUEST);
        }
        if (!loanDto.getProductId().equals(loanModel.getProductId())) {
            throw new LoanModificationException("Product ID cannot be modified.", HttpStatus.BAD_REQUEST);
        }
        if (!loanDto.getProductType().equals(loanModel.getProductType())) {
            throw new LoanModificationException("Product type cannot be modified.", HttpStatus.BAD_REQUEST);
        }

    }

    private void validateThatLoanTermIsWithinProductMinMax(LoanDto loanDto, WaiverRequest waiverRequest, ProductResponseDto product) {

        boolean isPrincipalWithRange = isPrincipalAmountWithinProductMinAndMax(loanDto, product.getResponseData());
        boolean isTenorWithinRange = isLoanTenorWithinProductMinAndMax(loanDto, product);

        if (!isPrincipalWithRange || !isTenorWithinRange) {
            if (waiverRequest == null) {
                String term = isPrincipalWithRange ? "Tenor is" : isTenorWithinRange ? "Principal is" : "Principal and Tenor are";
                throw new LoanModificationException(term + " not within the range configured on the loan product", HttpStatus.BAD_REQUEST);
            } else {
                if (!isPrincipalWithRange && waiverRequest.getNewPrincipal() == null) {
                    throw new LoanModificationException("Principal in the waiver request object cannot be null", HttpStatus.BAD_REQUEST);
                } else if (!isPrincipalWithRange && !loanDto.getPrincipal().equals(waiverRequest.getNewPrincipal())) {
                    throw new LoanModificationException("Principal in the waiver request object should be the same in the loan object", HttpStatus.BAD_REQUEST);

                } else if (!isTenorWithinRange && waiverRequest.getNewTenor() == null) {
                    throw new LoanModificationException("Tenor in the waiver request object cannot be null", HttpStatus.BAD_REQUEST);

                } else if (!isTenorWithinRange && !loanDto.getTenorValue().equals(waiverRequest.getNewTenor())) {
                    throw new LoanModificationException("Tenor in the waiver request object should be the same in the loan object", HttpStatus.BAD_REQUEST);
                }
            }
        }
    }

    private void validateThatUserHasLoanModificationCreationWriteOffAuthority(UserProfileDto userProfileDto, boolean isARequest, boolean waiverObjectIsNull) {

        String errorMessage = "";
        if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
            return;
        }

        if (isARequest) {
            if (!waiverObjectIsNull) {
                if (userProfileDto.getPermissions().contains(WAIVER_REQUEST_AUTHORITY)) {
                    return;
                } else {
                    errorMessage = "User lacks the right permission to initiate a waiver request";
                }
            } else if (waiverObjectIsNull) {
                if (userProfileDto.getPermissions().contains(LOAN_MODIFICATION_BOOKING_WRITE_OFF_LIQUIDATION_REQUEST_AUTHORITY)) {
                    return;
                } else {
                    errorMessage = "User lacks the right permission to modify a performing loan";
                }
            }
        } else {
            if (userProfileDto.getPermissions().contains(REVIEW_LOAN_MODIFICATION_BOOKING_WRITE_OFF_REQUEST_AUTHORITY) ||
                    userProfileDto.getPermissions().contains("AUTHORIZE_BOOKING_OR_RESTRUCTURING_REQUEST_OR_LIQUIDATION_OR_WRITE_OFF_REQUESTS")) {
                return;
            } else {
                errorMessage = "User lacks the right permission to review loan modification";
            }
        }

        throw new LoanLiquidationException("Access denied: " + errorMessage,
                HttpStatus.FORBIDDEN);
    }

    private void validateThatNoModificationRequestExists(UUID loanId) {
        Optional<LoanRequestModel> optionalLoanRequestModel = loanRequestRepository
                .findByLoanIdAndLoanRequestTypeInAndApplicationStage(loanId,
                        List.of(LoanRequestType.MODIFICATION, LoanRequestType.WAIVER_MODIFICATION), LoanActivityState.IN_REVIEW)
                .stream().findFirst();
        if (optionalLoanRequestModel.isPresent()) {
            throw new BadRequestException("A modification request on this loan:  " + loanId + " is still pending a review.");
        }
    }

    private LoanModel getLoanForModification(UUID loanId, String activity) {
        LoanModel loanModel = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new BadRequestException("Invalid loan id: " + loanId));
        if (!loanModel.getStatus().equals(LoanStatus.DISBURSED)
                && !loanModel.getStatus().equals(LoanStatus.EXPIRED)) {
            throw new BadRequestException("Loan must be DISBURSED or EXPIRED to be " + activity);
        }
        return loanModel;
    }

    private LoanModel getDisbursedLoan(UUID loanId, String activity) {
        LoanModel loan = loanRepository.findByLoanId(loanId)
                .orElseThrow(() -> new LoanLiquidationException(
                        "Loan with loan id: " + loanId + " does not exist",
                        HttpStatus.BAD_REQUEST));

        if (!Arrays.asList(LoanStatus.DISBURSED, LoanStatus.EXPIRED).contains(loan.getStatus())) {
            throw new LoanLiquidationException(
                    "Loan is neither disbursed nor expired and cannot be" + activity + ". Current loan status: " + loan.getStatus(),
                    HttpStatus.BAD_REQUEST);
        }

        return loan;

    }

    private void validateNewPrincipalAndUpdateLoanRequest(BigDecimal newPrincipal, BigDecimal systemCalcOutstandingPrincipal, LoanRequestModel loanRequestModel) {

        loanRequestModel.setPrincipal(newPrincipal);
        loanRequestModel.setDisburseAmount(null);

        // Difference between total outstanding principal and the new principal value
        BigDecimal difference = newPrincipal.subtract(systemCalcOutstandingPrincipal);
//        if (difference.compareTo(BigDecimal.ZERO) < 0) {
//            throw new LoanModificationException("new principal cannot be less than total outstanding principal",
//                    HttpStatus.BAD_REQUEST);
//        } else
        if (difference.compareTo(BigDecimal.ZERO) <= 0) {
            loanRequestModel.setInitiateDisbursement(false);
        } else if (difference.compareTo(BigDecimal.ZERO) > 0) {
            loanRequestModel.setDisburseAmount(roundBigDecimalAmount(difference));
        }
    }

    private LoanDto convertToLoanDto(LoanModel loanModel) {
        // Convert LoanModel to LoanDto
        LoanDto loanDto = new LoanDto();
//        BeanUtils.copyProperties(loanModel, loanDto);
        modelMapper.map(loanModel, loanDto);
        return loanDto;
    }

    private LoanDto convertToLoanDto(LoanRequestModel loanRequestModel) {
        // Convert LoanModel to LoanDto
        LoanDto loanDto = new LoanDto();
        BeanUtils.copyProperties(loanRequestModel, loanDto);
        return loanDto;
    }

//    public ObjectNode getChangedFieldsV2(LoanDto original, LoanDto updated) throws JsonProcessingException {
//        // Convert LoanDto objects to JsonNode
//        JsonNode originalJson = mapper.valueToTree(original);
//        JsonNode updatedJson = mapper.valueToTree(updated);
//
//        // Create ObjectNodes for old_data and new_data
//        ObjectNode oldData = mapper.createObjectNode();
//        ObjectNode newData = mapper.createObjectNode();
//
//        // Iterate over the fields and compare
//        Iterator<Map.Entry<String, JsonNode>> fields = originalJson.fields();
//        while (fields.hasNext()) {
//            Map.Entry<String, JsonNode> entry = fields.next();
//            String fieldName = entry.getKey();
//            JsonNode originalValue = entry.getValue();
//            JsonNode updatedValue = updatedJson.get(fieldName);
//
//            if (!originalValue.equals(updatedValue)) {
//                oldData.set(fieldName, originalValue);
//                newData.set(fieldName, updatedValue);
//            }
//        }
//
//        // Handle fields that are present in the updatedJson but not in the originalJson
//        Iterator<Map.Entry<String, JsonNode>> updatedFields = updatedJson.fields();
//        while (updatedFields.hasNext()) {
//            Map.Entry<String, JsonNode> entry = updatedFields.next();
//            String fieldName = entry.getKey();
//            if (!originalJson.has(fieldName)) {
//                oldData.set(fieldName, NullNode.getInstance());
//                newData.set(fieldName, entry.getValue());
//            }
//        }
//
//        // Create the final response object
//        ObjectNode response = mapper.createObjectNode();
//        response.set("oldData", oldData);
//        response.set("newData", newData);
//
//        return response;
//    }

    private Map<String, String> getChangedFields(LoanDto original, LoanDto updated) {
        Map<String, String> changes = new HashMap<>();
        try {
            for (Field field : LoanDto.class.getDeclaredFields()) {
                field.setAccessible(true);
                Object originalValue = field.get(original);
                Object updatedValue = field.get(updated);
                if (originalValue != null && !originalValue.equals(updatedValue)) {
                    changes.put(field.getName(), "from: " + originalValue + " to: " + updatedValue);
                } else if (originalValue == null && updatedValue != null) {
                    changes.put(field.getName(), "from: null to: " + updatedValue);
                }
            }
        } catch (IllegalAccessException e) {
            log.error("Error accessing fields for change detection: ", e);
        }
        return changes;
    }

    private void updateLoanRequestForReview(LoanRequestModel loanRequestModel, UserProfileDto userProfile) {
        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
        loanRequestModel.setLastModifiedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        loanRequestModel.setLastModifiedById(userProfile.getId());
        loanRequestModel.setIsLoanRequest(true);
        loanRequestModel.setSuperUser(userProfile.getIs_superuser());
        loanRequestModel.setStaff(userProfile.getIs_staff());
    }

    private LoanCheckerRequestDto createCheckerRequestDto() {
        LoanCheckerRequestDto checkerRequestDto = new LoanCheckerRequestDto();
        checkerRequestDto.setApprovalStatus(LoanActivityState.APPROVED);
        checkerRequestDto.setApproverComment("Superuser approval");
        return checkerRequestDto;
    }

    private void sendLoanApprovalNotification(LoanCheckerRequestDto request, LoanRequestModel updatedLoanRequest) {
        // Generate & persist in-app notification event and send email notifications to loan iniatiator, and other approvers
        LoanModel loan = new LoanModel();
        BeanUtils.copyProperties(updatedLoanRequest, loan);
        inAppNotificationService.generateInAppNotificationEvent(LoanActivityState.IN_ISSUE.equals(request.getApprovalStatus()) ? NotificationEventType.LOAN_APPROVAL_REJECTION_EVENT : NotificationEventType.LOAN_APPROVAL_EVENT,
                true, loan.getLoanId());
        if (LoanActivityState.APPROVED.equals(loan.getApplicationStage())) {
            emailNotificationService.sendEmailNotificationOnSuccessfulLoanApprovalAction(loan);
        } else if (LoanActivityState.IN_ISSUE.equals(loan.getApplicationStage())) {
            emailNotificationService.sendEmailNotificationOnLoanRejectionAction(updatedLoanRequest);
        }
    }

    private void populateAuditLog(SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService,
                                  Object responseBody, Object original, LocalDateTime startTime, StringBuilder changedFields, String debitAccountLedgers,
                                  String creditAccountLedgers, String loanEntryInformation, String loanAmount, String loanProduct, String customerId, String customerAccountId) throws JsonProcessingException {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, mapper.writeValueAsString(responseBody), mapper.writeValueAsString(original), startTime, "New Booking", changedFields.toString(),
                debitAccountLedgers, creditAccountLedgers, loanEntryInformation, loanAmount, loanProduct, customerId, customerAccountId, httpServletRequest);
    }

    private void lockInvestmentFunds(LoanAssetModel cashAsset, String accessToken) {
        try {
            log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InvestmentLockFunds");

            InvestmentLockResponseDto responseDto = investmentCashLockClient
                    .investmentCashLock(cashAsset.getCashInvestmentBookingId(), String.format("Bearer %s", accessToken))
                    .getBody();

            log.info("LoanService | confirmAction | changeLoanObjectStatusToApproved | InvestmentLockFunds | Response: {}",
                    mapper.writeValueAsString(responseDto));

            if (responseDto != null && !responseDto.isSucceeded()) {
                throw new InternalErrorException("Error: Unable to put lock on investment account." + responseDto.getMessage());
            }

        } catch (Exception exception) {
            log.error("LoanService | confirmAction | changeLoanObjectStatusToApproved | InvestmentLockFunds | Exception: {}",
                    exception.getLocalizedMessage());

            throw new InternalErrorException("Error occurred: " + exception.getLocalizedMessage());
        }
    }

    public boolean updateLoanRelationshipOfficer(UpdateLoanRelationshipOfficerRequestDto relationshipOfficerRequestDto, UUID loanId) {


        Optional<LoanModel> loanModelOptional = loanRepository.findByLoanId(loanId);

        if (loanModelOptional.isEmpty()) {
            return false;
        }

        LoanModel loanModel = loanModelOptional.get();

        loanModel.setRelationshipOfficer(relationshipOfficerRequestDto.getRelationshipOfficerId());
        loanModel.setRelationshipOfficerName(relationshipOfficerRequestDto.getRelationshipOfficerName());
        loanModel.setRelationshipOfficerBranch(relationshipOfficerRequestDto.getRelationshipOfficerBranch());
        loanModel.setRelationshipOfficerCode(relationshipOfficerRequestDto.getRelationshipOfficerCode());

        loanRepository.save(loanModel);

        return true;
    }

    private LoanModel fetchLoan(String loanAccount) {
        return loanRepository.findByLoanAccountAndStatus(loanAccount, LoanStatus.DISBURSED)
                .orElseThrow(() -> new NotFoundException("Loan account not found or not in DISBURSED status: " + loanAccount));
    }


    public ResponseBodyWrapperDto<String> updateSinglePenalInterestRate(LoanPenalInterestRateDto loanPenalInterestRateDto) {
        log.info("Starting Penalty interest rate update for loan account: {} - inside updateSinglePenalInterestRate method", loanPenalInterestRateDto.getLoanAccount());
        LoanModel loan = null;
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        try {
            validateThatUserHasTheRightAuthority(userProfileDto, true);
            loan = fetchLoan(loanPenalInterestRateDto.getLoanAccount());

            BigDecimal oldInterestRate = loan.getInterestRate();
            BigDecimal newInterestRate = loanPenalInterestRateDto.getInterestRate();
            log.info("Changing Penalty interest rate from {} to {}", oldInterestRate, newInterestRate);

            LoanRequestModel loanRequestModel = buildAndPersistLoanRequestModel(loan, userProfileDto, LoanRequestType.PENAL_INTEREST_RATE_MODIFICATION,
                    newInterestRate);
            // Validate new interest rate against product max limit
            validateProduct(loan, newInterestRate);

            if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setRequestId(loanRequestModel.getRequestId());
                return automaticallyApproveInterestRate(requestReviewDto);
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Request Penalty interest rate modification from " + oldInterestRate + "to " + newInterestRate, "", "", "", loan.getLoanId().toString(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), "PENALTY INTEREST RATE MODIFICATION REQUEST",
                    "Penalty Interest rate modification request initiated by " + userProfileDto.getFirstname(), userProfileDto,
                    "REVIEW", loanActivityRepository);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Penalty Interest rate change request created Successfully");

        } catch (Exception ex) {
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Request interest rate modification", "", "", "",
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanReRepaymentScheduleService | updateSingleInterestRate : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }
            throw ex;
        }
    }

    private ResponseBodyWrapperDto<String> automaticallyApproveInterestRate(RequestReviewDto requestReviewDto) {
        return reviewSinglePenalInterestRate(requestReviewDto);
    }

    private LoanRequestModel buildAndPersistLoanRequestModel(LoanModel loanModel, UserProfileDto userProfileDto,
                                                             LoanRequestType loanRequestType, BigDecimal newInterestRate) {

        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LoanRequestModel loanRequestModel = modelMapper.map(loanModel, LoanRequestModel.class);
        loanRequestModel.setRequestId(null);
        loanRequestModel.setLoanRequestType(loanRequestType);
        loanRequestModel.setCreatedBy(creatorFullName);
        loanRequestModel.setCreatedById(userProfileDto.getId());
        loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
        loanRequestModel.setIsLoanRequest(true);
        loanRequestModel.setType(InterestManagementType.PENALTY.name());
        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
        loanRequestModel.setLastModifiedBy(creatorFullName);
        loanRequestModel.setLastModifiedById(userProfileDto.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        loanRequestModel.setInterestRate(newInterestRate);
        return loanRequestRepository.save(loanRequestModel);
    }

    private void validateThatUserHasTheRightAuthority(UserProfileDto userProfileDto, boolean isARequest) {
        log.info("Validating user authority for operation. Permissions: {}", userProfileDto.getPermissions());
        if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
            return;
        }
        String requiredPermission = isARequest
                ? PENAL_INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY
                : PENAL_INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY;
        checkUserPermission(userProfileDto, requiredPermission);
    }

    private void checkUserPermission(UserProfileDto userProfileDto, String requiredPermission) {
        log.debug("Checking for permission: {}", requiredPermission);

        if (userProfileDto.getPermissions().contains(requiredPermission)) {
            return;
        }

        log.error("User lacks required permission: {}", requiredPermission);
        throw new LoanLiquidationException("Access denied: insufficient permissions for this operation", HttpStatus.FORBIDDEN);
    }

    public ResponseBodyWrapperDto<String> reviewSinglePenalInterestRate(RequestReviewDto requestReviewDto) {
        log.info("Starting Penalty interest rate update review for loan request id: {} - inside reviewSingleInterestRate method",
                requestReviewDto.getRequestId());
        LoanModel loan = null;
        AuditMetaInfoDto auditMetaInfoDto = new AuditMetaInfoDto();
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        LoanRequestModel request;

        try {
            String responseMessage = "";
            validateThatUserHasTheRightAuthority(userProfileDto, false);
            String loanActivityState = "";
            String loanActivityComment = "";
            String loanActivityNextAction = "";
            request = getTheLoanRequest(requestReviewDto);

            if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.REJECTED)) {

                log.info("Starting Rejection of penalty interest rate update review for loan account: {} - " +
                        "inside reviewSingleInterestRate method | rejecting penalty  interest rate change", request.getLoanAccount());

                updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.CLOSED_REJECTED,
                        LoanActivityState.IN_ISSUE, userProfileDto);
                responseMessage = "penalty Interest Rate Change Request Rejected.";
                loanActivityState = "REJECTED PENALTY  INTEREST RATE CHANGE REQUEST";
                loanActivityComment = "Rejected penalty interest rate change by ";
                loanActivityNextAction = "REJECTED";

            } else if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.APPROVED)) {
                log.info("Starting Approval  of penalty interest rate update review for loan account: {} - " +
                        "inside reviewSingleInterestRate method | Approving penalty interest rate change", request.getLoanAccount());

                loan = loanRepository.findByLoanAccountNumber(request.getLoanAccount());

                if (loan != null) {
                    updateLoanInterestRate(loan, request.getInterestRate());
                } else {
                    throw new BadRequestException("loan not found for this request id");
                }

                log.info("inside updateSingleInterestRate method | Loan found for account: {}, Current Interest Rate: {}%, old interest rate {}%",
                        loan.getLoanAccount(), loan.getInterestRate(), request.getInterestRate());


                updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.APPROVED,
                        LoanActivityState.APPROVED, userProfileDto);

                responseMessage = "penalty Interest Rate Change Request approved.";
                loanActivityState = "APPROVED PENALTY INTEREST RATE CHANGE";
                loanActivityComment = "Approved penalty interest rate change by ";
                loanActivityNextAction = "APPROVED";

            }

            assert loan != null;
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "penalty Interest Rate Change Request approved", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loan.getLoanAccount(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), loanActivityState,
                    loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction,
                    loanActivityRepository);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseMessage);

        } catch (Exception ex) {

            log.error("penalty Interest Rate Change  error message : {}", ex.getMessage(), ex);
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Approved penalty interest rate modification", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.error("penalty Interest Rate Change  error message : {}", ex.getMessage(), ex);
            }
            throw ex;
        }
    }


    private void updateAndStoreLoanRequest(UUID loanRequestId, LoanStatus status, LoanActivityState loanActivityState,
                                           UserProfileDto userProfileDto) {
        LoanRequestModel loanRequestModel = loanRequestRepository
                .findByRequestIdAndStatus(loanRequestId, LoanStatus.PENDING_APPROVAL).stream().findFirst()
                .orElseThrow(() -> new LoanLiquidationException("Request with this request id: "
                        + loanRequestId + " has either been closed or approved already", HttpStatus.BAD_REQUEST));

        String reviewerFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        loanRequestModel.setStatus(status);
        loanRequestModel.setApplicationStage(loanActivityState);
        loanRequestModel.setReviewer(reviewerFullName);
        loanRequestModel.setReviewedById(userProfileDto.getId());
        loanRequestModel.setRequestStatus(RequestStatusEnum.ACTIVE);
        loanRequestModel.setLastModifiedById(userProfileDto.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        loanRequestModel.setLastModifiedBy(reviewerFullName);
        loanRequestRepository.save(loanRequestModel);
    }


    private void updateLoanInterestRate(LoanModel loan, BigDecimal newInterestRate) {
        loan.setPenalInterest(newInterestRate);
        loanRepository.save(loan);
        log.info("Updated interest rate for loan account: {} to {}%", loan.getLoanAccount(), newInterestRate);
    }


    private LoanRequestModel getTheLoanRequest(RequestReviewDto requestReviewDto) {
        return loanRequestRepository.findByRequestIdAndLoanRequestTypeAndStatus(requestReviewDto.getRequestId(),
                        LoanRequestType.INTEREST_RATE_MODIFICATION, LoanStatus.PENDING_APPROVAL)
                .orElseThrow(() -> new BadRequestException("There is no loan request pending for this loan"));
    }

    private Optional<ProductModel> getProductForLoan(LoanModel loan) {
        return productRepository.findByIdAndIsActive(loan.getProductId());
    }

    private void validateProduct(LoanModel loan, BigDecimal newInterestRate) {
        Optional<ProductModel> productOpt = getProductForLoan(loan);

        if (productOpt.isEmpty()) {
            String errorMessage = String.format("Product (ID: %s) is inactive or not found for loan account: %s",
                    loan.getProductId(), loan.getLoanAccount());
            log.warn(errorMessage);
            throw new BadRequestException(errorMessage);
        }

        ProductModel product = productOpt.get();
        log.info("Product data retrieved with max interest rate of: {}%", product.getMaxInterestRate());

        if (!product.isHasPenalty()) {
            String errorMessage = String.format("Interest rate update failed for loan account: %s. New rate %.2f%%  has penalty set to false",
                    loan.getLoanAccount(), newInterestRate, BigDecimal.ZERO);
            log.warn(errorMessage);
            throw new BadRequestException(errorMessage);
        }
    }

    private boolean validateMaxProductInterestLimitForBulkLoan(LoanModel loan, BigDecimal newInterestRate) {
        Optional<ProductModel> productOpt = getProductForLoan(loan);

        if (productOpt.isEmpty()) {
            log.warn("Product (ID: {}) is inactive or not found for loan account: {}", loan.getProductId(), loan.getLoanAccount());
            return false;
        }
        ProductModel product = productOpt.get();
        log.info("Product data retrieved with max interest rate of: {}", product.getMaxInterestRate());

        if (product.getMaxInterestRate() != null) {
            if (isInterestRateExceedingLimit(newInterestRate, product.getMaxInterestRate())) {
                log.warn("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(), newInterestRate, product.getMaxInterestRate());
                return false;
            }
        } else {
            if (isInterestRateExceedingLimit(newInterestRate, BigDecimal.ZERO)) {
                log.warn("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(), newInterestRate, BigDecimal.ZERO);
                return false;
            }
        }
        return true;
    }

    private boolean isInterestRateExceedingLimit(BigDecimal newRate, BigDecimal maxRate) {
        return newRate.compareTo(maxRate) > 0;
    }

    public ResponseBodyWrapperDto<Page<LoanModel>> fetchAllActiveLoans(LoanFetchType fetchType, Pageable pageable) {
        mapper.registerModule(new JavaTimeModule());
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        try {
            Page<LoanModel> loanModelPage;

            if (fetchType.equals(LoanFetchType.ACTIVE)) {
                // Fetch Active loans
                List<LoanStatus> loanStatuses = List.of(LoanStatus.DISBURSED);
                List<LoanActivityState> loanActivityStates = List.of(LoanActivityState.APPROVED, LoanActivityState.NON_PERFORMING, LoanActivityState.PERFORMING);
                loanModelPage = loanRepository.findAllByStatusInAndRequestStatusAndApplicationStageIn(
                        loanStatuses, RequestStatusEnum.ACTIVE,
                        loanActivityStates, pageable);
            } else {
                // Fetch all loans
                loanModelPage = loanRepository.findAll(pageable);
            }
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", startTime, "view all active loans", loanMap.toString(),
                    "", "", "", "", "", "", "", httpServletRequest);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), loanModelPage);
        } catch (Exception e) {
            throw new InternalErrorException("Error fetching active loan:", e);
        }
    }

    public ResponseBodyWrapperDto<CustomRepaymentSummaryResponse> customLoanDetails(CustomRepaymentSummaryRequest request) {
        LocalDate actualEndDate = getExtendedLoanTenor(request, request.getLoanEffectiveDate());
        LocalDate repaymentEndDate = getExtendedLoanTenor(request, request.getRepaymentStartDate());
        TemporalAmount oneInterval = buildInterval(request, 1);
        LocalDate shortenAnniversary = minusSafe(repaymentEndDate, oneInterval);
        CustomRepaymentSummaryResponse response = CustomRepaymentSummaryResponse.builder()
                .loanEffectiveDate(request.getLoanEffectiveDate())
                .loanEffectiveEndDate(actualEndDate)
                .shortenLoanTenorValue(calculateDaysBetween(request.getLoanEffectiveDate(), shortenAnniversary))
                .shortenLoanTenorPeriod(LoanTenorPeriod.DAYS)
                .extendedLoanTenorValue(calculateDaysBetween(request.getLoanEffectiveDate(), repaymentEndDate))
                .extendedLoanTenorPeriod(LoanTenorPeriod.DAYS)
                .shortenPeriod(calculateDaysBetween(shortenAnniversary, actualEndDate))
                .extendedPeriod(calculateDaysBetween(actualEndDate, repaymentEndDate))
                .shortenAnniversaryDay(shortenAnniversary)
                .extendedAnniversaryDay(repaymentEndDate)
                .build();

        return new ResponseBodyWrapperDto<>(createResponseStatusDto(), response);
    }

    public Integer calculateDaysBetween(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Dates must not be null");
        }
        long days = Math.abs(ChronoUnit.DAYS.between(startDate, endDate));
        return Math.toIntExact(days);
    }


    private LocalDate getExtendedLoanTenor(CustomRepaymentSummaryRequest request, LocalDate startDate) {
        return loanRepaymentScheduleService.calculateLoanEndDate(
                startDate,
                request.getLoanTenorValue(),
                request.getLoanTenorPeriod().name()
        );
    }

    private TemporalAmount buildInterval(CustomRepaymentSummaryRequest request, int multiplier) {
        int step = Math.max(1, (request.getInterval() == null ? 1 : request.getInterval())) * Math.max(1, multiplier);
        return switch (request.getRepaymentFrequency()) {
            case DAYS -> Period.ofDays(step);
            case WEEKS -> Period.ofWeeks(step);
            case MONTHS -> Period.ofMonths(step);
            case QUARTERS -> Period.ofMonths(3 * step);
            case YEARS -> Period.ofYears(step);
            default ->
                    throw new IllegalArgumentException("Unsupported repayment frequency: " + request.getRepaymentFrequency());
        };
    }

    private LocalDate minusSafe(LocalDate date, TemporalAmount amount) {
        if (date == null) throw new IllegalArgumentException("Date must not be null");
        if (amount == null) throw new IllegalArgumentException("Interval amount must not be null");
        return date.minus(amount);
    }
}

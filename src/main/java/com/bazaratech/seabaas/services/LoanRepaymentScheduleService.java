package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.AuditMetaInfoDto;
import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.LoanInterestRateDto;
import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.LoanTermsDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.RepaymentDateDto;
import com.bazaratech.seabaas.dto.request.RepaymentScheduleRequestDto;
import com.bazaratech.seabaas.dto.request.RequestReviewDto;
import com.bazaratech.seabaas.dto.response.LoanRepaymentScheduleResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.InterestManagementType;
import com.bazaratech.seabaas.enums.InterestValueEffectiveDateEnum;
import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.enums.LoanCustomTenorPeriod;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanRequestReview;
import com.bazaratech.seabaas.enums.LoanRequestType;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.enums.MoratoriumTypeEnum;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.ExcelProcessingException;
import com.bazaratech.seabaas.exceptions.LoanLiquidationException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.lms.InterestRateHistoryModel;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.lms.LoanRequestModel;
import com.bazaratech.seabaas.model.lms.LoanTranchModel;
import com.bazaratech.seabaas.model.lms.ProductModel;
import com.bazaratech.seabaas.repository.lms.InterestRateHistoryRepository;
import com.bazaratech.seabaas.repository.lms.LoanActivityRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.LoanRequestRepository;
import com.bazaratech.seabaas.repository.lms.LoanTranchRepository;
import com.bazaratech.seabaas.repository.lms.ProductRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.ExcelProcessingUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.bazaratech.seabaas.util.SpringContext;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.DAYS_IN_MONTH;
import static com.bazaratech.seabaas.util.CommonUtil.DAYS_IN_WEEK;
import static com.bazaratech.seabaas.util.CommonUtil.DAYS_IN_YEAR;
import static com.bazaratech.seabaas.util.CommonUtil.DAY_VALUE;
import static com.bazaratech.seabaas.util.CommonUtil.MONTHS_IN_QUARTER;
import static com.bazaratech.seabaas.util.CommonUtil.MONTHS_IN_YEAR;
import static com.bazaratech.seabaas.util.CommonUtil.WEEKS_IN_YEAR;
import static com.bazaratech.seabaas.util.CommonUtil.convertLoanTenorToRepaymentFrequencyPeriod;
import static com.bazaratech.seabaas.util.CommonUtil.getLocalDate;
import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static com.bazaratech.seabaas.util.DateTimeUtil.getCurrentTimestamp;

/**
 * Service class responsible for generating and managing the loan repayment schedule.
 * <p>
 * This service calculates and provides the repayment schedule for a given loan. The schedule
 * includes details about each installment, such as the repayment amount, interest, and due date.
 * It helps in managing both amortizing loans (where principal and interest are paid in fixed
 * installments) and interest-only loans (where only interest is paid during the term and the
 * principal is paid in full at the end).
 * </p>
 **/
@Service
public class LoanRepaymentScheduleService {
    public static final String INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY = "INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY";
    public static final String INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY = "INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY";
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final LoanTranchRepository loanTranchRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final ModelMapper modelMapper;
    private final CommonUtil commonUtil;
    private final InterestRateHistoryRepository interestRateHistoryRepository;
    private final RetrieveProductCreditFactoryDetails retrieveProductCreditFactoryDetails;
    private final ProductRepository productRepository;
    private final LoanActivityRepository loanActivityRepository;
    Map<String, String> changedFields = new HashMap<>();
    //    private final static Logger log = LoggerFactory.getLogger(LoanRepaymentScheduleService.class);
    @Autowired
    private LoggerUtil log;

    @Autowired
    public LoanRepaymentScheduleService(LoanRepository loanRepository,
                                        RetrieveProductCreditFactoryDetails productDetails,
                                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil,
                                        AuditLogPublisherService auditLogPublisherService, LoanRequestRepository loanRequestRepository,
                                        LoanTranchRepository loanTranchRepository,
                                        LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, ModelMapper modelMapper,
                                        CommonUtil commonUtil, InterestRateHistoryRepository interestRateHistoryRepository,
                                        RetrieveProductCreditFactoryDetails retrieveProductCreditFactoryDetails,
                                        ProductRepository productRepository, LoanActivityRepository loanActivityRepository) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.loanRequestRepository = loanRequestRepository;
        this.productDetails = productDetails;
        this.loanTranchRepository = loanTranchRepository;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.modelMapper = modelMapper;
        this.commonUtil = commonUtil;
        this.interestRateHistoryRepository = interestRateHistoryRepository;
        this.retrieveProductCreditFactoryDetails = retrieveProductCreditFactoryDetails;
        this.productRepository = productRepository;
        this.loanActivityRepository = loanActivityRepository;
    }


    public static BigDecimal toMonths(String period, int tenor) {
        if (period == null) {
            throw new IllegalArgumentException("Period must not be null");
        }

        return switch (period.toUpperCase()) {
            case "DAYS" -> {
                int remainingDays = CommonUtil.DAYS_IN_MONTH - (tenor % CommonUtil.DAYS_IN_MONTH);
                int fullMonth = tenor / CommonUtil.DAYS_IN_MONTH;
                BigDecimal dayInMonth = BigDecimal.valueOf(remainingDays)
                        .divide(BigDecimal.valueOf(CommonUtil.DAYS_IN_MONTH), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                yield BigDecimal.valueOf(fullMonth).add(dayInMonth);
            }
            case "WEEKS" -> {
                int daysSkipped = tenor * 7;
                int daysRemaining = CommonUtil.DAYS_IN_MONTH - (daysSkipped % CommonUtil.DAYS_IN_MONTH);
                int fullMonth = daysSkipped / CommonUtil.DAYS_IN_MONTH;
                BigDecimal dayInMonth = BigDecimal.valueOf(daysRemaining)
                        .divide(BigDecimal.valueOf(CommonUtil.DAYS_IN_MONTH), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                yield BigDecimal.valueOf(fullMonth).add(dayInMonth);
            }
            case "MONTHS" -> BigDecimal.valueOf(tenor);
            case "YEARS", "YEAR", "ANNUALLY" -> BigDecimal.valueOf(tenor * 12L);
            case "QUARTERLY" -> BigDecimal.valueOf(tenor * 3L);
            case "BI_ANNUALLY" -> BigDecimal.valueOf(tenor * 6L);
            default -> throw new IllegalArgumentException("Unsupported period: " + period);
        };
    }


    public static BigDecimal toWeeks(String period, int value) {
        return switch (period.toUpperCase()) {
            case "DAYS" -> BigDecimal.valueOf(value).divide(BigDecimal.valueOf(DAYS_IN_WEEK),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            case "WEEKS" -> BigDecimal.valueOf(value);
            case "MONTHS" -> BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(4.345)); // approx weeks/month
            default -> throw new IllegalArgumentException("Unsupported period: " + period);
        };
    }

    public static BigDecimal toYears(String period, int value) {
        return switch (period.toUpperCase()) {
            case "DAYS" -> BigDecimal.valueOf(value)
                    .divide(BigDecimal.valueOf(DAYS_IN_YEAR),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            case "WEEKS" -> BigDecimal.valueOf(value)
                    .divide(BigDecimal.valueOf(WEEKS_IN_YEAR),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            case "MONTHS" -> BigDecimal.valueOf(value)
                    .divide(BigDecimal.valueOf(MONTHS_IN_YEAR),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            case "YEARS" -> BigDecimal.valueOf(value);
            default -> throw new IllegalArgumentException("Unsupported period: " + period);
        };
    }

    public static BigDecimal toDays(String period, int value) {
        return switch (period.toUpperCase()) {
            case "DAYS" -> BigDecimal.valueOf(value);
            case "WEEKS" -> BigDecimal.valueOf(value)
                    .multiply(BigDecimal.valueOf(DAYS_IN_WEEK));
            case "MONTHS" -> BigDecimal.valueOf(value)
                    .multiply(BigDecimal.valueOf(DAYS_IN_MONTH)); // avg days/month
            case "YEARS" -> BigDecimal.valueOf(value)
                    .multiply(BigDecimal.valueOf(DAYS_IN_YEAR)); // assuming non-leap years
            default -> throw new IllegalArgumentException("Unsupported period: " + period);
        };
    }


    /// //////////////////////////////////////////////////////////

    public static EffectiveLoanDetailsDto getEffectiveLoanDetails(LoanModel loanDetails, Boolean isPartialLiquidation,
                                                                  Boolean isLoanModification) {
        LoggerUtil log = SpringContext.getBean(LoggerUtil.class);
        int tenorInRepaymentFrequencyTerms;

        if (isPartialLiquidation && !isLoanModification) {
            // TenorInRepaymentPeriodTerms set here is the remaining repayment frequency on
            // the schedule
            tenorInRepaymentFrequencyTerms = loanDetails.getTenorValue();

        } else {
            tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(loanDetails);
        }

        BigDecimal periodRate = calculateEffectiveRate(loanDetails.getInterestRate(),
                loanDetails.getRepaymentFrequency(), loanDetails.getCustomTenorDuration());

        BigDecimal dailyRate = calculateEffectiveRate(loanDetails.getInterestRate(), LoanRepaymentFrequency.DAILY,
                loanDetails.getCustomTenorDuration());
        int totalTenorInDays = calculateTotalTenorInDays(loanDetails);

        log.info("interestRate: {}", loanDetails.getInterestRate());
        log.info("period rate: {}", periodRate);
        log.info("daily rate: {}", dailyRate);

        EffectiveLoanDetailsDto effectiveLoanDetails = new EffectiveLoanDetailsDto();
        effectiveLoanDetails.setPeriodRate(periodRate);
        effectiveLoanDetails.setTenorInRepaymentPeriodTerms(tenorInRepaymentFrequencyTerms);
        effectiveLoanDetails.setDailyRate(dailyRate);
        effectiveLoanDetails.setTotalTenorInDays(totalTenorInDays);

        return effectiveLoanDetails;
    }

    public static int calculateTotalTenorInDays(LoanModel loanDetails) {
        return switch (loanDetails.getRepaymentFrequency()) {
            case DAILY -> loanDetails.getTenorValue() * CommonUtil.DAY_VALUE;
            case WEEKLY -> loanDetails.getTenorValue() * CommonUtil.DAYS_IN_WEEK;
            case MONTHLY -> loanDetails.getTenorValue() * CommonUtil.DAYS_IN_MONTH;
            case QUARTERLY -> loanDetails.getTenorValue() * CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER;
            case BI_ANNUALLY -> loanDetails.getTenorValue() * CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR;
            case ANNUALLY -> loanDetails.getTenorValue() * CommonUtil.DAYS_IN_YEAR;
            case CUSTOM -> switch (loanDetails.getCustomTenorDuration()) {
                case DAYS -> loanDetails.getCustomTenor() * DAY_VALUE;
                case WEEKS -> loanDetails.getCustomTenor() * DAYS_IN_WEEK;
                case MONTHS -> loanDetails.getCustomTenor() * DAYS_IN_MONTH;
                case QUARTERS -> loanDetails.getCustomTenor() * DAYS_IN_MONTH * MONTHS_IN_QUARTER;
                case YEARS -> loanDetails.getCustomTenor() * DAYS_IN_YEAR;
            };
        };
    }

    public static BigDecimal calculateEffectiveRate(BigDecimal interestRate, LoanRepaymentFrequency repaymentFrequency,
                                                    LoanCustomTenorPeriod customTenorDuration) {
        BigDecimal denominator = switch (repaymentFrequency) {
            case DAILY -> BigDecimal.valueOf(100L * CommonUtil.DAYS_IN_YEAR);
            case WEEKLY -> BigDecimal.valueOf(100L * CommonUtil.WEEKS_IN_YEAR);
            case MONTHLY -> BigDecimal.valueOf(100L * CommonUtil.MONTHS_IN_YEAR);
            case QUARTERLY -> BigDecimal.valueOf((100L * CommonUtil.MONTHS_IN_YEAR) / CommonUtil.MONTHS_IN_QUARTER);
            case BI_ANNUALLY -> BigDecimal.valueOf((100L * CommonUtil.MONTHS_IN_YEAR) / CommonUtil.MONTHS_IN_HALF_YEAR);
            case ANNUALLY -> BigDecimal.valueOf(100);
            case CUSTOM -> switch (customTenorDuration) {
                case DAYS -> BigDecimal.valueOf(100L * DAY_VALUE);
                case WEEKS -> BigDecimal.valueOf(100L * WEEKS_IN_YEAR);
                case MONTHS -> BigDecimal.valueOf(100L * MONTHS_IN_YEAR);
                case QUARTERS -> BigDecimal.valueOf((100 * MONTHS_IN_YEAR) / MONTHS_IN_QUARTER);
                case YEARS -> BigDecimal.valueOf(100);
            };
        };


        if (interestRate != null && interestRate.compareTo(BigDecimal.ZERO) != 0) {
            return interestRate.divide(denominator, 6, RoundingMode.HALF_UP);
        }

        return BigDecimal.ZERO;
    }

    public static int getGracePeriodInDays(ProductResponseDto productResponseDto) {
        LoggerUtil log = SpringContext.getBean(LoggerUtil.class);
        int gracePeriod = 0;

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null &&
                productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure() != null) {
            gracePeriod = switch (productResponseDto.getResponseData().getChargeAndTaxResponse()
                    .getGracePeriodTenure()) {
                case HOURS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue();
                case DAYS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue();
                case WEEKS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue()
                        * CommonUtil.DAYS_IN_WEEK;
                case MONTHS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue()
                        * CommonUtil.DAYS_IN_MONTH;
                case YEARS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue()
                        * CommonUtil.DAYS_IN_YEAR;
            };

            log.info("gracePeriod: {loan details}",
                    productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue());
        }

        log.info("gracePeriod: {}", gracePeriod);
        return gracePeriod;
    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(UUID loanId,
                                                                    Boolean isLoanRequest,
                                                                    Boolean isLoanModification, Boolean isPartialLiquidation, Boolean moveAccrualsToNewSchedule) {

        Optional<LoanModel> loanOptional = Optional.empty();
        Optional<LoanRequestModel> reqOptional = Optional.empty();

        if (isLoanRequest) {
            log.info("Loan Request ID: {}", loanId);
            reqOptional = Optional.of(loanRequestRepository.findById(loanId)).orElseThrow(() -> new BadRequestException("Loan request not found"));
        } else {
            log.info("Loan ID: {}", loanId);
            loanOptional = Optional.of(loanRepository.findById(loanId)).orElseThrow(() -> new BadRequestException("Loan not found"));
        }

        if (!(loanOptional == null) && loanOptional.isPresent()) {

            LoanModel loanDetails = loanOptional.get();
            if (loanDetails.isCreditLine()) {
                // credit line does not have a repayment schedule, so return an empty schedule.
                return new LoanRepaymentScheduleDto[0];
            }
            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                    || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            if (loanDetails.isTranchedDisbursementEnabled()) {

                List<LoanTranchModel> tranches = loanTranchRepository.findAllByLoanId(loanId);

                if (tranches == null || tranches.isEmpty()) {
                    log.info("No tranches found for loan with loan ID {}", loanId);
                    return new LoanRepaymentScheduleDto[0];
                } else {

                    BigDecimal[] totalDisbursedAmount = { BigDecimal.ZERO };
                    tranches.forEach(tranch -> {
                        totalDisbursedAmount[0] = totalDisbursedAmount[0].add(tranch.getAmount());

                    });
                    // TODO: generate schedule based on tranche usage

                    return generateLoanRepaymentSchedule(loanDetails, isLoanRequest, isLoanModification,
                            isPartialLiquidation, moveAccrualsToNewSchedule, totalDisbursedAmount[0]);
                }

            } else {
                return generateLoanRepaymentSchedule(loanDetails, isLoanRequest,
                        isLoanModification, isPartialLiquidation, moveAccrualsToNewSchedule, BigDecimal.ZERO);
            }

        } else if (!(reqOptional == null) && reqOptional.isPresent()) {
            LoanModel loanDetails = new LoanModel();
            LoanRequestModel loanRequest = reqOptional.get();

            BeanUtils.copyProperties(loanRequest, loanDetails);
            loanDetails.setRequestId(loanRequest.getRequestId());

            if (loanDetails.isCreditLine()) {
                // credit line does not have a repayment schedule, so return an empty schedule.
                return new LoanRepaymentScheduleDto[0];
            }
            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                    || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            if (loanDetails.isTranchedDisbursementEnabled()) {

                List<LoanTranchModel> tranches = loanTranchRepository.findAllByRequestId(loanId);

                if (tranches == null || tranches.isEmpty()) {
                    log.info("No tranches found for loan with loan request ID {}", loanId);
                    return new LoanRepaymentScheduleDto[0];
                } else {

                    BigDecimal[] totalDisbursedAmount = { BigDecimal.ZERO };
                    tranches.forEach(tranch -> {
                        totalDisbursedAmount[0] = totalDisbursedAmount[0].add(tranch.getAmount());

                    });
                    // TODO: generate schedule based on tranche usage
                    return generateLoanRepaymentSchedule(loanDetails, isLoanRequest, isLoanModification,
                            isPartialLiquidation, moveAccrualsToNewSchedule, totalDisbursedAmount[0]);
                }

            } else {
                return generateLoanRepaymentSchedule(loanDetails, isLoanRequest,
                        isLoanModification, isPartialLiquidation, moveAccrualsToNewSchedule, BigDecimal.ZERO);
            }

        } else {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                    "", "", LocalDateTime.now(), "generate-repayment-schedule", changedFields.toString(), null, "", "",
                    httpServletRequest);
            throw new BadRequestException("Loan with loan ID " + loanId + " not found");
        }

    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(RepaymentScheduleRequestDto request,
                                                                    Boolean isLoanRequest,
                                                                    Boolean isLoanModification, Boolean isPartialLiquidation, Boolean moveAccrualsToNewSchedule) {

        if (request.isTemporary()) {
            LoanModel requestModel = new LoanModel();
            requestModel.setInterestRate(request.getInterestRate());
            requestModel.setTenorValue(request.getTenorValue());
            requestModel.setTenorPeriod(request.getTenorPeriod());
            requestModel.setIsMoratoriumReq(request.getIsMoratoriumReq());
            requestModel.setMoratoriumValue(request.getMoratoriumValue());
            requestModel.setMoratoriumPeriod(request.getMoratoriumPeriod());
            requestModel.setMoratoriumDuration(request.getMoratoriumDuration());
            requestModel.setRepaymentFrequency(request.getRepaymentFrequency());
            requestModel.setPrincipal(request.getPrincipal());
            requestModel.setEquityContribution(request.getEquityContribution());
            requestModel.setRepaymentPattern(request.getRepaymentPattern());
            requestModel.setGracePeriod(request.getGracePeriod());
            requestModel.setIsGraceReq(request.getIsGraceReq());
            requestModel.setGraceValue(request.getGraceValue());
            requestModel.setBulletType(request.getBulletType());
            requestModel.setProductId(request.getProductId());
            if (request.getCustomStartDate() != null) {
                requestModel.setRepaymentStartDate(request.getCustomStartDate().toLocalDateTime().toLocalDate());
            } else {
                requestModel.setRepaymentStartDate(request.getRepaymentStartDate());
            }
            requestModel.setCustomTenor(request.getCustomTenor());
            requestModel.setCustomTenorDuration(request.getCustomTenorDuration());
            return generateLoanRepaymentSchedule(requestModel, isLoanRequest,
                    isLoanModification, isPartialLiquidation, moveAccrualsToNewSchedule, request.getPrincipal());

        } else {
            LoanModel oldLoanRequest = loanRepository.findById(request.getLoanId())
                    .orElseThrow(() -> new NotFoundException("Loan not found"));

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator
                    .calculate(oldLoanRequest, true);

            LoanTermsDto loanTermRequest = new LoanTermsDto();
            loanTermRequest.setPrincipal(request.getPrincipal());
            loanTermRequest.setTenorValue(request.getTenorValue());
            loanTermRequest.setTenorPeriod(request.getTenorPeriod());
            loanTermRequest.setInterestRate(request.getInterestRate());
            loanTermRequest.setRepaymentStartDate(request.getRepaymentStartDate());
            loanTermRequest.setRepaymentPattern(request.getRepaymentPattern());
            LoanTermsDto determinedLoanTerms = commonUtil
                    .determineLoanTerms(loanTermRequest, oldLoanRequest, loanOutstandingBalanceDto);

            if (!determinedLoanTerms.getIsAtLeastOneLoanTermModified()) {
                List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = loanRepaymentScheduleRepository
                        .findAllByLoanIdAndPaymentStatusOrderByDueDateAsc(oldLoanRequest.getLoanId(),
                                LoanRepaymentStatus.NOT_DUE);

                return loanRepaymentScheduleModels.stream()
                        .map(model -> modelMapper.map(model, LoanRepaymentScheduleDto.class))
                        .toList().toArray(new LoanRepaymentScheduleDto[0]);

            }

            oldLoanRequest.setInterestRate(request.getInterestRate());
            oldLoanRequest.setTenorValue(request.getTenorValue());
            oldLoanRequest.setTenorPeriod(request.getTenorPeriod());
            oldLoanRequest.setIsMoratoriumReq(request.getIsMoratoriumReq());
            oldLoanRequest.setMoratoriumValue(request.getMoratoriumValue());
            oldLoanRequest.setMoratoriumPeriod(request.getMoratoriumPeriod());
            oldLoanRequest.setMoratoriumDuration(request.getMoratoriumDuration());
            oldLoanRequest.setRepaymentFrequency(request.getRepaymentFrequency());
            oldLoanRequest.setPrincipal(request.getPrincipal());
            oldLoanRequest.setEquityContribution(request.getEquityContribution());
            oldLoanRequest.setRepaymentPattern(request.getRepaymentPattern());
            oldLoanRequest.setGracePeriod(request.getGracePeriod());
            oldLoanRequest.setIsGraceReq(request.getIsGraceReq());
            oldLoanRequest.setBulletType(request.getBulletType());
            oldLoanRequest.setGraceValue(request.getGraceValue());
            oldLoanRequest.setProductId(request.getProductId());
            if (request.getCustomStartDate() != null) {
                oldLoanRequest.setRepaymentStartDate(request.getCustomStartDate().toLocalDateTime().toLocalDate());
            } else {
                oldLoanRequest.setRepaymentStartDate(request.getRepaymentStartDate());
            }
            oldLoanRequest.setCustomTenor(request.getCustomTenor());
            oldLoanRequest.setCustomTenorDuration(request.getCustomTenorDuration());

            return generateLoanRepaymentSchedule(oldLoanRequest, isLoanRequest,
                    isLoanModification, isPartialLiquidation, moveAccrualsToNewSchedule, request.getPrincipal());
        }
    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(LoanModel loanDetails,
                                                                    Boolean isLoanRequest,
                                                                    Boolean isLoanModification,
                                                                    Boolean isPartialLiquidation,
                                                                    Boolean moveAccrualsToNewSchedule,
                                                                    BigDecimal totalDisbursedAmount) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LocalDate startDate = LocalDate.now();
        /*
         * if (loanDetails.getInterestValueScheduledDate() != null){
         * startDate =
         * LocalDate.from(loanDetails.getInterestValueScheduledDate().toLocalDateTime())
         * ;
         * }
         */

        if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
            throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
        }


        // calculate interest on the loan
        BigDecimal totalInterestOnLoan;
        BigDecimal periodicRepaymentAmount;
        BigDecimal loanPrincipal; // loan principal declared here

        EffectiveLoanDetailsDto effectiveInterestRatePerPeriod = getEffectiveLoanDetails(loanDetails,
                isPartialLiquidation, isLoanModification);

        RepaymentDateDto repaymentDateDto = calculateFirstRepaymentDate(loanDetails,
                effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms(), startDate, isPartialLiquidation,
                isLoanModification);

        LoanRepaymentScheduleDto[] finalLoanSchedule = new LoanRepaymentScheduleDto[repaymentDateDto
                .getRemainTenure()];

        // calculate loan principal by factoring in equity contribution
        // TODO: refactor this to a method to use the isEquityContribution flag once
        // done from frontend
        // commenting this out to ignore equity contribution in loan schedule creation

        // if (loanDetails.getEquityContribution() != null) {
        // BigDecimal equityContribution = loanDetails.getPrincipal()
        // .multiply(new BigDecimal(loanDetails.getEquityContribution()))
        // .divide(new BigDecimal(100), CommonUtil.LARGE_DECIMAL_RESOLUTION,
        // RoundingMode.HALF_EVEN);

        // loanPrincipal = loanDetails.getPrincipal().subtract(equityContribution);
        // } else {
        // loanPrincipal = loanDetails.getPrincipal();
        // }

        if (loanDetails.isTranchedDisbursementEnabled()) {
            loanPrincipal = totalDisbursedAmount;
        } else {
            loanPrincipal = loanDetails.getPrincipal();
        }

        if (loanPrincipal.doubleValue() <= 0) {
            throw new BadRequestException("Invalid loan principal: Principal cannot be less than or equal to 0.0");
        }

        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {

            BigDecimal installmentInterest = BigDecimal.ZERO;
            BigDecimal installmentPrincipal = BigDecimal.ZERO;
            BigDecimal outstandingPrincipal = loanPrincipal;

            if (BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getPeriodRate())) {
                periodicRepaymentAmount = outstandingPrincipal.divide(
                        new BigDecimal(repaymentDateDto.getRemainTenure()).subtract(new BigDecimal(repaymentDateDto.getMoratoriumTenure())), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
            } else {

                if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_only)) {
                    checkMoratorium(repaymentDateDto);
                    periodicRepaymentAmount = outstandingPrincipal
                            .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()
                                    * Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                    repaymentDateDto.getRemainTenure()
                                            - repaymentDateDto.getMoratoriumTenure() - repaymentDateDto.getMoratoriumTenure())))
                            .divide(BigDecimal
                                            .valueOf(
                                                    Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                                            repaymentDateDto.getRemainTenure()
                                                                    - repaymentDateDto.getMoratoriumTenure())
                                                            - 1),
                                    CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

                } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Interest_only)) {
                    checkMoratorium(repaymentDateDto);

                    periodicRepaymentAmount = outstandingPrincipal
                            .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()
                                    * Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                    repaymentDateDto.getRemainTenure()
                                            - repaymentDateDto.getMoratoriumTenure())))
                            .divide(BigDecimal
                                            .valueOf(
                                                    Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                                            repaymentDateDto.getRemainTenure()
                                                                    - repaymentDateDto.getMoratoriumTenure())
                                                            - 1),
                                    CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

                } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest))  {
//                    int tenor = repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure();
//                    checkMoratorium(repaymentDateDto);
//                    periodicRepaymentAmount = outstandingPrincipal
//                            .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()
//                                    * Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()), tenor)))
//                            .divide(BigDecimal.valueOf(Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()), tenor) - 1),
//                                    CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                    int totalTenure = repaymentDateDto.getRemainTenure();
                    int moratoriumTenure = repaymentDateDto.getMoratoriumTenure();
                    int repaymentTenure = totalTenure - moratoriumTenure;

                    if (repaymentTenure <= 0) {
                        throw new IllegalArgumentException("Repayment tenure must be greater than 0 after moratorium.");
                    }

                    BigDecimal ratePerPeriod = effectiveInterestRatePerPeriod.getPeriodRate();
                    BigDecimal onePlusRate = BigDecimal.ONE.add(ratePerPeriod);

                    BigDecimal numerator = outstandingPrincipal.multiply(
                            ratePerPeriod.multiply(onePlusRate.pow(repaymentTenure, MathContext.DECIMAL64))
                    );

                    BigDecimal denominator = onePlusRate.pow(repaymentTenure, MathContext.DECIMAL64)
                            .subtract(BigDecimal.ONE, MathContext.DECIMAL64);

                    periodicRepaymentAmount = numerator.divide(
                            denominator, CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN
                    );
                } else {
                    log.info("No Moratorium");
                    periodicRepaymentAmount = outstandingPrincipal
                            .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()
                                    * Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()), (repaymentDateDto.getRemainTenure() -  repaymentDateDto.getMoratoriumTenure()))))
                            .divide(BigDecimal.valueOf(Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()), repaymentDateDto.getRemainTenure()) - 1),
                                    CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                }

            }

            LocalDate repaymentDate = repaymentDateDto.getStartDate();

            if (loanDetails.getInterestValueScheduledDate() != null && loanDetails.getInterestValueEffectiveDate()
                    .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
                repaymentDate = LocalDate.from(loanDetails.getInterestValueScheduledDate().toLocalDateTime());
            }

            int graceperiodAddition = calculateGracePeriodAddition(loanDetails);

            // if (loanDetails.getInterestValueScheduledDate() != null && loanDetails.getInterestValueEffectiveDate()
            //         .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
            //     graceperiodAddition = getPeriodInDays(loanDetails.getInterestValueScheduledDate());
            // }

            for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {

                log.info("outstandingPrincipal: {}", outstandingPrincipal);
                log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getPeriodRate());

                LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                LocalDate dueDate = repaymentDate;
                LocalDate scheduleStartDate = startDate;
                BigDecimal thisRepaymentAmount = periodicRepaymentAmount;

                if ((loanDetails.getRepaymentStartDate() != null && !isPartialLiquidation) ||
                        (loanDetails.getInterestValueScheduledDate() != null &&
                                loanDetails.getInterestValueEffectiveDate()
                                        .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE))) {
                    dueDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i - 1, dueDate);
                    }
                }  else if (isPartialLiquidation) {
                    dueDate = getRepayemntDueDate(loanDetails, i, repaymentDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    }
                }else {
                    dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    }
                }

                // set opening principal balance before repayment.
                nextLoanSchedule
                        .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                if (BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getPeriodRate())) {
                    installmentPrincipal = periodicRepaymentAmount;
                    outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                } else {

                    if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_only)) {

//                        if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
                        if (i < (repaymentDateDto.getMoratoriumTenure())) {
                            installmentInterest = outstandingPrincipal.multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                            installmentPrincipal = BigDecimal.ZERO;
                            thisRepaymentAmount = installmentInterest;
                        } else {
                            installmentInterest = outstandingPrincipal.multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                            installmentPrincipal = periodicRepaymentAmount.subtract(installmentInterest);
                            outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                            thisRepaymentAmount = installmentInterest;
                        }
                    } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Interest_only)) {
//                        if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
                        if (i < (repaymentDateDto.getMoratoriumTenure())) {
                            installmentInterest = outstandingPrincipal
                                    .multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                            installmentPrincipal = BigDecimal.ZERO;
                            thisRepaymentAmount = installmentInterest;
                        } else {
                            installmentInterest = outstandingPrincipal
                                    .multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                            installmentPrincipal = periodicRepaymentAmount.subtract(installmentInterest);
                            outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                            thisRepaymentAmount = periodicRepaymentAmount;
                        }

                    } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest)) {
//                        if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
                        if (i < (repaymentDateDto.getMoratoriumTenure())) {
                            installmentInterest = BigDecimal.ZERO;
                            installmentPrincipal = BigDecimal.ZERO;
                            thisRepaymentAmount = BigDecimal.ZERO;
                        } else {
                            installmentInterest = outstandingPrincipal.multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                            installmentPrincipal = periodicRepaymentAmount.subtract(installmentInterest);
                            outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                            thisRepaymentAmount = periodicRepaymentAmount;
                        }

                    } else {
                        log.info("No Moratorium");
                        installmentInterest = outstandingPrincipal.multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                        installmentPrincipal = periodicRepaymentAmount.subtract(installmentInterest);
                        outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                        thisRepaymentAmount = periodicRepaymentAmount;
                    }

                }

                // set balance principal after repayment.
                nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                log.info("periodicRepaymentAmount: {}", thisRepaymentAmount);
                log.info("installmentInterest: {}", installmentInterest);

                nextLoanSchedule.setDueDate(dueDate);
                nextLoanSchedule.setScheduleStartDate(scheduleStartDate);
                nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));

                nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(thisRepaymentAmount));
                nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                nextLoanSchedule.setInterest(roundBigDecimalAmount(installmentInterest));
                nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                nextLoanSchedule
                        .setCreatedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                nextLoanSchedule.setCreatedById(userProfile.getId());
                nextLoanSchedule.setDateCreated(LocalDateTime.now());
                nextLoanSchedule.setLastModifiedBy(userProfile.getEmail());
                nextLoanSchedule.setLastModifiedById(userProfile.getId());
                nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                nextLoanSchedule.setLoanId(loanDetails.getLoanId());
                nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                nextLoanSchedule.setTenantId(userProfile.getTenant_id());

                log.info("array count: {}", i);
                finalLoanSchedule[i] = nextLoanSchedule;
            }

        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {

            if (BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getDailyRate())) {
                totalInterestOnLoan = BigDecimal.ZERO;
            } else {
//                totalInterestOnLoan = loanPrincipal.multiply(
//                        effectiveInterestRatePerPeriod.getDailyRate().multiply(
//                                BigDecimal.valueOf(effectiveInterestRatePerPeriod.getTotalTenorInDays())));
                totalInterestOnLoan = loanPrincipal.multiply(effectiveInterestRatePerPeriod.getPeriodRate());
            }

            log.info("outstandingPrincipal: {}", loanPrincipal);
            log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getPeriodRate());
            log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms());
            log.info("totalInterestOnLoan: {}", totalInterestOnLoan);

            // periodicRepaymentAmount = loanPrincipal.add(totalInterestOnLoan).divide(
            // BigDecimal.valueOf(repaymentDateDto.getRemainTenure()),
            // CommonUtil.DECIMAL_RESOLUTION,
            // RoundingMode.HALF_EVEN);

            BigDecimal outstandingPrincipal = loanPrincipal;
            BigDecimal installmentPrincipal = BigDecimal.ZERO;
            BigDecimal installmentInterest = BigDecimal.ZERO;

            BigDecimal totalTenor = BigDecimal.ZERO;
            BigDecimal moroMonths = BigDecimal.ZERO;
            BigDecimal remainMonths = BigDecimal.ZERO;

            if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_only)) {
                checkMoratorium(repaymentDateDto);
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()),
                        CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
                BigDecimal totalMoratoriumInterest  = totalInterestOnLoan.multiply(BigDecimal.valueOf(loanDetails.getTenorValue()));
                installmentInterest = totalMoratoriumInterest.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

            } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Interest_only)) {
                checkMoratorium(repaymentDateDto);
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
                BigDecimal totalMoratoriumInterest  = totalInterestOnLoan.multiply(BigDecimal.valueOf(loanDetails.getTenorValue()));
                installmentInterest = totalMoratoriumInterest.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()),
                        CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

            } else

            if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest)) {

                if (loanDetails.getTenorPeriod().toString().equals(LoanTenorPeriod.MONTHS.name())) {
                    remainMonths = toMonths(String.valueOf(loanDetails.getTenorPeriod()), repaymentDateDto.getRemainTenure());
                    moroMonths = toMonths(loanDetails.getMoratoriumPeriod(), repaymentDateDto.getMoratoriumTenure());
                    totalTenor = remainMonths.subtract(moroMonths);
                } else if (loanDetails.getTenorPeriod().toString().equals(LoanTenorPeriod.WEEKS.name())) {
                    if(loanDetails.getMoratoriumPeriod().equals("MONTHS")) {

                    }else {
                        remainMonths = toWeeks(String.valueOf(loanDetails.getTenorPeriod()), repaymentDateDto.getRemainTenure());
                        moroMonths = toWeeks(loanDetails.getMoratoriumPeriod(), repaymentDateDto.getMoratoriumTenure());
                        totalTenor = remainMonths.subtract(moroMonths);
                    }
                }else if (loanDetails.getTenorPeriod().toString().equals(LoanTenorPeriod.YEARS.name())) {
                    if(loanDetails.getMoratoriumPeriod().equals("MONTHS")) {
                        remainMonths = BigDecimal.valueOf(repaymentDateDto.getRemainTenure());
                        moroMonths = BigDecimal.valueOf( repaymentDateDto.getMoratoriumTenure());
                    }else {
                        remainMonths = toYears(String.valueOf(loanDetails.getTenorPeriod()), repaymentDateDto.getRemainTenure());
                        moroMonths = toYears(loanDetails.getMoratoriumPeriod(), repaymentDateDto.getMoratoriumTenure());
                    }
                    totalTenor = remainMonths.subtract(moroMonths);
                }else if (loanDetails.getTenorPeriod().toString().equals(LoanTenorPeriod.DAYS.name())) {
                    remainMonths = toDays(String.valueOf(loanDetails.getTenorPeriod()), repaymentDateDto.getRemainTenure());
                    moroMonths = toDays(loanDetails.getMoratoriumPeriod(), repaymentDateDto.getMoratoriumTenure());
                    totalTenor = remainMonths.subtract(moroMonths);
                }

                if (loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.NOT_INCLUDED_IN_LOAN)) {
                    installmentPrincipal = loanPrincipal.divide(totalTenor, CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                    BigDecimal totalMoratoriumInterest = totalInterestOnLoan.multiply(BigDecimal.valueOf(loanDetails.getTenorValue()));
//                        BigDecimal totalMoratoriumInterest = totalInterestOnLoan.multiply(toMonths(loanDetails.getTenorPeriod().name(), loanDetails.getTenorValue()));
                    installmentInterest = totalMoratoriumInterest.divide(totalTenor, CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                }else {
//                        installmentPrincipal = loanPrincipal.divide(
//                                BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()), CommonUtil.DECIMAL_RESOLUTION,
//                                RoundingMode.HALF_EVEN);
//                        BigDecimal totalMoratoriumInterest = totalInterestOnLoan.multiply(BigDecimal.valueOf(loanDetails.getTenorValue()));
//                        installmentInterest = totalMoratoriumInterest.divide(
//                                BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
//                                RoundingMode.HALF_EVEN);

                    int wholeParts = moroMonths.intValue();
                    BigDecimal fraction = moroMonths.subtract(BigDecimal.valueOf(wholeParts));
                    BigDecimal principalPeriods = remainMonths.subtract(BigDecimal.valueOf(wholeParts)).add(fraction);
                    if (wholeParts <= 1) {
                        principalPeriods = principalPeriods.subtract(BigDecimal.ONE);
                    }
                    installmentPrincipal = loanPrincipal.divide(principalPeriods, CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                    BigDecimal totalMoratoriumInterest = totalInterestOnLoan.multiply(BigDecimal.valueOf(repaymentDateDto.getRemainTenure()));
                    installmentInterest = totalMoratoriumInterest.divide(principalPeriods, CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                }
            } else {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
//                installmentInterest = totalInterestOnLoan.divide(
//                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
//                        RoundingMode.HALF_EVEN);
                installmentInterest = totalInterestOnLoan;
            }

            int graceperiodAddition = calculateGracePeriodAddition(loanDetails);

            // if (loanDetails.getInterestValueScheduledDate() != null && loanDetails.getInterestValueEffectiveDate()
            //         .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
            //     graceperiodAddition = getPeriodInDays(loanDetails.getInterestValueScheduledDate());
            // }

            // log.info("periodicRepaymentAmount: {}", periodicRepaymentAmount);

            for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {

                LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                LocalDate repaymentDate = repaymentDateDto.getStartDate();
                LocalDate scheduleStartDate = startDate;
                LocalDate dueDate = repaymentDate;

                if ((loanDetails.getRepaymentStartDate() != null && !isPartialLiquidation) ||
                        (loanDetails.getInterestValueScheduledDate() != null &&
                                loanDetails.getInterestValueEffectiveDate()
                                        .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE))) {
                    dueDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i - 1, dueDate);
                    }
                } else if (isPartialLiquidation) {
                    dueDate = getRepayemntDueDate(loanDetails, i, repaymentDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    }
                } else {
                    dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    }
                }

                if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_only)) {

//                    if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
                    if (i < (repaymentDateDto.getMoratoriumTenure())) {

                        nextLoanSchedule.setPrincipal(BigDecimal.ZERO);
                        nextLoanSchedule.setInterest(roundBigDecimalAmount(installmentInterest));
                        nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(installmentInterest));

                        // set opening principal balance before repayment.
                        nextLoanSchedule
                                .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                        // outstandingPrincipal = outstandingPrincipal - outstandingPrincipal will
                        // remain the same
                        // set balance principal after repayment.
                        nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                    } else {
                        nextLoanSchedule.setPrincipal(installmentPrincipal);
                        nextLoanSchedule.setInterest(roundBigDecimalAmount(installmentInterest));
                        nextLoanSchedule
                                .setTotalAmount(roundBigDecimalAmount(installmentPrincipal.add(installmentInterest)));
                        nextLoanSchedule
                                .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                        outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                        nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                    }
                } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Interest_only)) {

//                    if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
                    if (i < (repaymentDateDto.getMoratoriumTenure())) {
                        nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                        nextLoanSchedule.setInterest(BigDecimal.ZERO);
                        nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(installmentPrincipal));

                        // set opening principal balance before repayment.
                        nextLoanSchedule
                                .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                        outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                        // set balance principal after repayment.
                        nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                    } else {

                        nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                        nextLoanSchedule.setInterest(installmentInterest);
                        nextLoanSchedule
                                .setTotalAmount(roundBigDecimalAmount(installmentPrincipal.add(installmentInterest)));

                        // set opening principal balance before repayment.
                        nextLoanSchedule
                                .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                        outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                        // set balance principal after repayment.
                        nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                    }

                } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest)) {


//                    if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {

//                    BigDecimal morMonthsBd = toMonths(loanDetails.getMoratoriumPeriod(), repaymentDateDto.getMoratoriumTenure());
                    int morMonths = moroMonths.setScale(0, RoundingMode.CEILING).intValue();
                    if (i < morMonths) {
//                       if (morMonthsBd.compareTo(BigDecimal.valueOf(i+1)) < 1) {
                        BigDecimal floor = moroMonths.setScale(0, RoundingMode.FLOOR);
                        BigDecimal fraction = moroMonths.remainder(BigDecimal.ONE);
                        if (BigDecimal.valueOf(i).compareTo(floor) == 0
                                &&  fraction.compareTo(BigDecimal.ZERO) > 0) {
                            BigDecimal fractional = moroMonths.remainder(BigDecimal.ONE);
                            BigDecimal installmentPrincipalMor = installmentPrincipal.multiply(fractional);
                            BigDecimal interest = installmentInterest.multiply(fractional);
                            nextLoanSchedule.setPrincipal(installmentPrincipalMor);
                            nextLoanSchedule.setInterest(interest);
                            nextLoanSchedule.setTotalAmount(installmentPrincipalMor.add(interest));
                            nextLoanSchedule.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                            outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipalMor);
                            nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                        } else {
                            nextLoanSchedule.setPrincipal(BigDecimal.ZERO);
                            nextLoanSchedule.setInterest(BigDecimal.ZERO);
                            nextLoanSchedule.setTotalAmount(BigDecimal.ZERO);
                            nextLoanSchedule.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                            nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                        }
                        // set opening principal balance before repayment.

                    } else {
                        nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                        nextLoanSchedule.setInterest(installmentInterest);
                        nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(installmentPrincipal.add(installmentInterest)));

                        // set opening principal balance before repayment.
                        nextLoanSchedule.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                        outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                        // set balance principal after repayment.
                        nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                    }

                } else {
                    nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                    nextLoanSchedule.setInterest(installmentInterest);
                    nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(installmentPrincipal.add(installmentInterest)));
                    nextLoanSchedule.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                    outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                    // set balance principal after repayment.
                    nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                }

                nextLoanSchedule.setDueDate(dueDate);
                nextLoanSchedule.setScheduleStartDate(scheduleStartDate);
                nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));
                nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                nextLoanSchedule.setCreatedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                nextLoanSchedule.setCreatedById(userProfile.getId());
                nextLoanSchedule.setDateCreated(LocalDateTime.now());
                nextLoanSchedule.setLastModifiedBy(
                        String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                nextLoanSchedule.setLastModifiedById(userProfile.getId());
                nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                nextLoanSchedule.setLoanId(loanDetails.getLoanId());
                nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                nextLoanSchedule.setTenantId("tenant-id");

                finalLoanSchedule[i] = nextLoanSchedule;
            }

        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {

            totalInterestOnLoan = loanPrincipal.multiply(effectiveInterestRatePerPeriod.getPeriodRate()
                    .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms())));

            LocalDate repaymentDate = repaymentDateDto.getStartDate();

            if (BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getDailyRate())) {
                totalInterestOnLoan = BigDecimal.ZERO;
            } else {
                totalInterestOnLoan = loanPrincipal.multiply(effectiveInterestRatePerPeriod.getDailyRate()
                        .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getTotalTenorInDays())));
            }

            log.info("outstandingPrincipal: {}", loanPrincipal);
            log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getPeriodRate());
            log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms());
            log.info("totalInterestOnLoan: {}", totalInterestOnLoan);

            // no principal is paid until the end of the loan tenor for bullet // repayment
            BigDecimal outstandingPrincipal = loanPrincipal;
            int graceperiodAddition = calculateGracePeriodAddition(loanDetails);

            // if (loanDetails.getInterestValueScheduledDate() != null && loanDetails.getInterestValueEffectiveDate()
            //         .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
            //     graceperiodAddition = getPeriodInDays(loanDetails.getInterestValueScheduledDate());
            // }

            for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {
                LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                LocalDate scheduleStartDate = startDate;
                LocalDate dueDate = repaymentDate;

                if ((loanDetails.getRepaymentStartDate() != null && !isPartialLiquidation) ||
                        (loanDetails.getInterestValueScheduledDate() != null &&
                                loanDetails.getInterestValueEffectiveDate()
                                        .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE))) {
                    dueDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i - 1, dueDate);
                    }
                }  else if (isPartialLiquidation) {
                    dueDate = getRepayemntDueDate(loanDetails, i, repaymentDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    }
                } else {
                    dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    }
                }

                BigDecimal princpalPerSchedule = BigDecimal.ZERO;
                BigDecimal interestPerSchedule = BigDecimal.ZERO;

                if (loanDetails.getBulletType().equals(BulletType.PRINCIPAL_REPAYMENT)) {

                    periodicRepaymentAmount = outstandingPrincipal.divide(
                            BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                            RoundingMode.HALF_EVEN);
                    princpalPerSchedule = periodicRepaymentAmount;
                    interestPerSchedule = BigDecimal.ZERO;
                    outstandingPrincipal = outstandingPrincipal.subtract(periodicRepaymentAmount);

                    if (i == repaymentDateDto.getRemainTenure() - 1) {
                        princpalPerSchedule = periodicRepaymentAmount;
                        periodicRepaymentAmount = periodicRepaymentAmount.add(totalInterestOnLoan);
                        interestPerSchedule = totalInterestOnLoan;
                        scheduleStartDate = startDate;
                        outstandingPrincipal = BigDecimal.ZERO;
                    }

                } else if (loanDetails.getBulletType().equals(BulletType.NO_REPAYMENT)) {
                    periodicRepaymentAmount = BigDecimal.ZERO;
                    princpalPerSchedule = BigDecimal.ZERO;
                    interestPerSchedule = BigDecimal.ZERO;

                    if (i == repaymentDateDto.getRemainTenure() - 1) {
                        princpalPerSchedule = outstandingPrincipal;
                        periodicRepaymentAmount = periodicRepaymentAmount.add(outstandingPrincipal)
                                .add(totalInterestOnLoan);
                        interestPerSchedule = totalInterestOnLoan;
                        outstandingPrincipal = BigDecimal.ZERO;
                        scheduleStartDate = startDate;
                    }

                } else {

                    periodicRepaymentAmount = totalInterestOnLoan.divide(
                            BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                            RoundingMode.HALF_EVEN);
                    princpalPerSchedule = BigDecimal.ZERO;

                    if (i == 0) {
                        interestPerSchedule = periodicRepaymentAmount;
                    } else {
                        interestPerSchedule = periodicRepaymentAmount;
                    }

                    if (i == repaymentDateDto.getRemainTenure() - 1) {
                        interestPerSchedule = periodicRepaymentAmount;
                        periodicRepaymentAmount = periodicRepaymentAmount.add(loanPrincipal);
                        princpalPerSchedule = outstandingPrincipal;
                        outstandingPrincipal = BigDecimal.ZERO;
                    }

                }

                nextLoanSchedule.setDueDate(dueDate);
                nextLoanSchedule.setScheduleStartDate(scheduleStartDate);
                nextLoanSchedule
                        .setOpeningPrincialBalance(roundBigDecimalAmount(princpalPerSchedule));
                nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                nextLoanSchedule.setDueDate(dueDate);
                assert dueDate != null;
                nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));

                nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(periodicRepaymentAmount));
                nextLoanSchedule.setPrincipal(roundBigDecimalAmount(princpalPerSchedule));
                nextLoanSchedule.setInterest(roundBigDecimalAmount(interestPerSchedule));
                nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                nextLoanSchedule
                        .setCreatedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                nextLoanSchedule.setCreatedById(userProfile.getId());
                nextLoanSchedule.setDateCreated(LocalDateTime.now());
                nextLoanSchedule.setLastModifiedBy(
                        String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                nextLoanSchedule.setLastModifiedById(userProfile.getId());
                nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                nextLoanSchedule.setLoanId(loanDetails.getLoanId());
                nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                nextLoanSchedule.setTenantId(userProfile.getTenant_id());

                finalLoanSchedule[i] = nextLoanSchedule;
            }
        } else {

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                    "", "", LocalDateTime.now(),
                    "Generate repayment schedule", "", "", "",
                    loanDetails.getLoanAccount(), loanDetails.getPrincipal().toString(),
                    loanDetails.getProductName(), loanDetails.getCustomerNumber(), loanDetails.getAcctNo(),
                    httpServletRequest);

            if (!isLoanRequest) {
                updateLoanRepaymentSchedule(loanDetails.getLoanId(), finalLoanSchedule, loanDetails,
                        repaymentDateDto.getStartDate(), moveAccrualsToNewSchedule);
            }

            return finalLoanSchedule;
        }

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                "", "", LocalDateTime.now(),
                "Generate repayment schedule", "", "", "",
                loanDetails.getLoanAccount(), loanDetails.getPrincipal().toString(),
                loanDetails.getProductName(), loanDetails.getCustomerNumber(), loanDetails.getAcctNo(),
                httpServletRequest);

        if (!isLoanRequest) {
            updateLoanRepaymentSchedule(loanDetails.getLoanId(), finalLoanSchedule, loanDetails,
                    repaymentDateDto.getStartDate(), moveAccrualsToNewSchedule);
        }

        return finalLoanSchedule;

    }

    private void checkMoratorium(RepaymentDateDto repaymentDateDto) {
//        if (repaymentDateDto.getRemainTenure() <= repaymentDateDto.getMoratoriumTenure()) {
//            throw new BadRequestException(
//                    "Invalid moratorium: Remaining tenure must be greater than moratorium tenure."
//            );
//        }
    }

    private RepaymentDateDto calculateFirstRepaymentDate(LoanModel loanDetails, int effectiveTenor,
                                                         LocalDate startDate, boolean isPartialLiquidation, boolean isLoanModification) {

        // LocalDate starDate = LocalDate.now();
        RepaymentDateDto repaymentDateDto = new RepaymentDateDto();

        if (isPartialLiquidation && !isLoanModification) {
            repaymentDateDto.setRemainTenure(loanDetails.getTenorValue());
            repaymentDateDto.setStartDate(loanDetails.getRepaymentStartDate());
            if (loanDetails.getMoratoriumType() == null) {
                loanDetails.setMoratoriumType(MoratoriumTypeEnum.None);
            } else {
                repaymentDateDto.setMoratoriumType(loanDetails.getMoratoriumType());
            }
            repaymentDateDto.setMoratoriumTenure(0);

            log.info("partial liquidation remainTenure: {}", repaymentDateDto.getRemainTenure());
            log.info("partial liquidation start date - last due date: {}", repaymentDateDto.getStartDate());
            return repaymentDateDto;
        }

        int remainTenure = effectiveTenor;
        int moratoriumTenor = loanDetails.getMoratoriumValue();

        log.info("is Moratorium required: {}", loanDetails.getIsMoratoriumReq());
        log.info("loan Moratorium period:  {}", loanDetails.getMoratoriumPeriod());
        log.info("loan Moratorium type from loan details:  {}", loanDetails.getMoratoriumType());

        if (loanDetails.getIsMoratoriumReq()) {

            repaymentDateDto.setMoratoriumType(loanDetails.getMoratoriumType()); // setting moratorium type

            if (loanDetails.getMoratoriumValue() > 0) {
                if (loanDetails.getMoratoriumPeriod().equals("DAYS")) {
                    if (loanDetails.getRepaymentFrequency().equals("DAILY")) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequency().equals("WEEKLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.DAYS_IN_WEEK;
                    } else if (loanDetails.getRepaymentFrequency().equals("MONTHLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                    } else if (loanDetails.getRepaymentFrequency().equals("QUARTERLY")) {
                        moratoriumTenor = moratoriumTenor
                                / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH
                                * CommonUtil.MONTHS_IN_HALF_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor
                                / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
                        switch (loanDetails.getCustomTenorDuration()) {
                            case WEEKS -> {
                                moratoriumTenor = moratoriumTenor / CommonUtil.DAYS_IN_WEEK;
                            }
                            case MONTHS -> {
                                moratoriumTenor = moratoriumTenor
                                        / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                            }
                            case QUARTERS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH
                                        * CommonUtil.MONTHS_IN_QUARTER);
                            }
                            case YEARS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH
                                        * CommonUtil.MONTHS_IN_YEAR);
                            }
                        }
                    }

                    if (loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.NOT_INCLUDED_IN_LOAN)) {
                        startDate = LocalDate.now().plusDays(1);
                    }
                    log.info("starDate days: {}", startDate);

                } else if (loanDetails.getMoratoriumPeriod().equals("WEEKS")) {
                    if (loanDetails.getRepaymentFrequency().equals("DAILY")) {
                        moratoriumTenor = moratoriumTenor * CommonUtil.DAYS_IN_WEEK;
                    } else if (loanDetails.getRepaymentFrequency().equals("WEEKLY")) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequency().equals("MONTHLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                    } else if (loanDetails.getRepaymentFrequency().equals("QUARTERLY")) {
                        moratoriumTenor = moratoriumTenor
                                / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH
                                * CommonUtil.MONTHS_IN_HALF_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor
                                / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
                        switch (loanDetails.getCustomTenorDuration()) {
                            case WEEKS -> {
                                moratoriumTenor = moratoriumTenor;
                            }
                            case MONTHS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.WEEKS_IN_MONTH);
                            }
                            case QUARTERS -> {
                                moratoriumTenor = moratoriumTenor
                                        / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                            }
                            case YEARS -> {
                                moratoriumTenor = moratoriumTenor
                                        / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                            }
                        }
                    }

                    if (loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.NOT_INCLUDED_IN_LOAN)) {
                        startDate = LocalDate.now().plusWeeks(1);
                    }

                    log.info("starDate weeks: {}", startDate);

                } else if (loanDetails.getMoratoriumPeriod().equals("MONTHS")) {
                    if (loanDetails.getRepaymentFrequency().equals("DAILY")) {
                        moratoriumTenor = moratoriumTenor * (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                    } else if (loanDetails.getRepaymentFrequency().equals("WEEKLY")) {
                        moratoriumTenor = moratoriumTenor * CommonUtil.WEEKS_IN_MONTH;
                    } else if (loanDetails.getRepaymentFrequency().equals("MONTHLY")) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequency().equals("QUARTERLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_QUARTER;
                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_HALF_YEAR;
                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_YEAR;
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
                        switch (loanDetails.getCustomTenorDuration()) {
                            case WEEKS -> {
                                moratoriumTenor = moratoriumTenor * CommonUtil.WEEKS_IN_MONTH;
                            }
                            case MONTHS -> {
                                moratoriumTenor = moratoriumTenor;
                            }
                            case QUARTERS -> {
                                moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_QUARTER;
                            }
                            case YEARS -> {
                                moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_YEAR;
                            }
                        }
                    }

                    if (loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.NOT_INCLUDED_IN_LOAN)) {
                        startDate = LocalDate.now().plusMonths(1);
                    }

                    log.info("starDate months: {}", startDate);

                    //                else if (loanDetails.getMoratoriumPeriod().equals("YEARS")) {
//                    if (loanDetails.getRepaymentFrequency().equals("DAILY")) {
//                        moratoriumTenor = moratoriumTenor
//                                * (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
//                    } else if (loanDetails.getRepaymentFrequency().equals("WEEKLY")) {
//                        moratoriumTenor = moratoriumTenor * (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
//                    } else if (loanDetails.getRepaymentFrequency().equals("MONTHLY")) {
//                        moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_YEAR;
//                    } else if (loanDetails.getRepaymentFrequency().equals("QUARTERLY")) {
//                        moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_QUARTER;
//                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
//                        moratoriumTenor = moratoriumTenor * 2;
//                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
//                        moratoriumTenor = moratoriumTenor;
//                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
//                        switch (loanDetails.getCustomTenorDuration()) {
//                            case WEEKS -> {
//                                moratoriumTenor = moratoriumTenor
//                                        * (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
//                            }
//                            case MONTHS -> {
//                                moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_YEAR;
//                            }
//                            case QUARTERS -> {
//                                moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_QUARTER;
//                            }
//                            case YEARS -> {
//                                moratoriumTenor = moratoriumTenor;
//                            }
//
//                        }
//                    }
//                }

                } else if (loanDetails.getMoratoriumPeriod().equals("YEARS")) {
                    if (loanDetails.getRepaymentFrequency().equals("DAILY")) {
                        moratoriumTenor = moratoriumTenor
                                * (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("WEEKLY")) {
                        moratoriumTenor = moratoriumTenor * (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("MONTHLY")) {
                        moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_YEAR;
                    } else if (loanDetails.getRepaymentFrequency().equals("QUARTERLY")) {
                        moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_QUARTER;
                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor * 2;
                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
                        switch (loanDetails.getCustomTenorDuration()) {
                            case WEEKS -> {
                                moratoriumTenor = moratoriumTenor
                                        * (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                            }
                            case MONTHS -> {
                                moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_YEAR;
                            }
                            case QUARTERS -> {
                                moratoriumTenor = moratoriumTenor * CommonUtil.MONTHS_IN_QUARTER;
                            }
                            case YEARS -> {
                                moratoriumTenor = moratoriumTenor;
                            }
                        }
                    }
//                    startDate = LocalDate.now().plusYears(moratoriumTenor);
//                    log.info("startDate years: {}", startDate);
                }


            } else {
                throw new BadRequestException("Moratorium period cannot be less than 1");
            }

            if (loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.NOT_INCLUDED_IN_LOAN)) {
                remainTenure = remainTenure + moratoriumTenor;
            }

        } else {
            repaymentDateDto.setMoratoriumType(MoratoriumTypeEnum.None);
        }

        // use start date as repayment start date if it is set
        if (loanDetails.getRepaymentStartDate() != null) {
            startDate = loanDetails.getRepaymentStartDate();
        }

        log.info("remainTenure: {}", remainTenure);
        log.info("moratoriumTenor: {}", moratoriumTenor);
        log.info("final start date: {}", startDate);
        log.info("moratoriumType: {}", repaymentDateDto.getMoratoriumType());

        // Remove this after fixing custom repayment frequency issues
        // if (loanDetails.getCustomTenor() != null && loanDetails.getCustomTenor() > 0)
        // {
        // remainTenure = remainTenure / loanDetails.getCustomTenor();
        // }

        repaymentDateDto.setStartDate(startDate);
        repaymentDateDto.setRemainTenure(remainTenure);
        repaymentDateDto.setMoratoriumTenure(moratoriumTenor);
        return repaymentDateDto;

    }

    private  LocalDate getStartDate(LoanModel loanDetails) {
        LocalDate startDate = LocalDate.now();
        if (loanDetails.getMoratoriumPeriod().equals("WEEKS")) {
            startDate = startDate.plusWeeks(loanDetails.getMoratoriumValue());
        } else if (loanDetails.getMoratoriumPeriod().equals("MONTHS")) {
            startDate = startDate.plusMonths(loanDetails.getMoratoriumValue());
        } else if (loanDetails.getMoratoriumPeriod().equals("YEARS")) {
            startDate = startDate.plusYears(loanDetails.getMoratoriumValue());
        }
        return startDate;
    }

    public LoanRepaymentScheduleResponseDto getLoanRepaymentScheduleList(UUID loanId) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

        LoanModel loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan for loanId: " + loanId + " not found"));

        LoanRepaymentScheduleResponseDto loanRepaymentScheduleResponseDto = generateLoanRepaymentDetails(loan);

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
                "", "", LocalDateTime.now(),
                "Generate repayment schedule", "", "", "",
                loan.getLoanAccount(), loan.getPrincipal().toString(),
                loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(), httpServletRequest);
        // log.info("LoanRepaymentScheduleService | getLoanRepaymentScheduleList |
        // AuditLog Response: {}", new Gson().toJson(responseDto));
        return loanRepaymentScheduleResponseDto;
    }

    public LoanRepaymentScheduleResponseDto generateLoanRepaymentDetails(LoanModel loan) {
        List<LoanRepaymentScheduleModel> rawLoanSchedule = loanRepaymentScheduleRepository
                .findByLoanIdOrderByDueDateAsc(loan.getLoanId());
        List<LoanRepaymentScheduleDto> loanRepaymentScheduleDtoList = new ArrayList<LoanRepaymentScheduleDto>();
        BigDecimal openingPrincialBalance = loan.getPrincipal();

        BigDecimal totalAccuredInterest = BigDecimal.ZERO;
        BigDecimal totalFees = BigDecimal.ZERO;
        BigDecimal totalPaidPrincipal = BigDecimal.ZERO;
        BigDecimal totalPaidInterest = BigDecimal.ZERO;
        BigDecimal totalPaidFees = BigDecimal.ZERO;
        BigDecimal totalOutstandingPrincipal = BigDecimal.ZERO;
        BigDecimal totalOutstandingInterest = BigDecimal.ZERO;
        BigDecimal totalPrincipal = BigDecimal.ZERO;
        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalOutstandingFees = BigDecimal.ZERO;
        BigDecimal totalAccuredPenalty = BigDecimal.ZERO;
        BigDecimal totalLoanRepaymentAmount = BigDecimal.ZERO;
        BigDecimal totalPastDueObligationAmount = BigDecimal.ZERO;

        int daysInArrears = calculateDaysInArrears(loan);

        boolean seenTheOldestLateSchedule = false;

        for (LoanRepaymentScheduleModel loanRepaymentScheduleModel : rawLoanSchedule) {

            log.info("Loan outstanding principal balance is : {} | Loan Repayment Schedule",
                    handleNullPointer(loanRepaymentScheduleModel != null && loanRepaymentScheduleModel.getOutstandingPrincipalBalance() != null ?
                            loanRepaymentScheduleModel.getOutstandingPrincipalBalance() : null));

            totalPrincipal = loanRepaymentScheduleModel.getPrincipal() != null
                    ? loanRepaymentScheduleModel.getPrincipal().add(totalPrincipal)
                    : totalPrincipal;
            totalInterest = loanRepaymentScheduleModel.getInterest() != null
                    ? loanRepaymentScheduleModel.getInterest().add(totalInterest)
                    : totalInterest;
            totalAccuredInterest = loanRepaymentScheduleModel.getInterestAccrued() != null
                    ? loanRepaymentScheduleModel.getInterestAccrued().add(totalAccuredInterest)
                    : totalAccuredInterest;
            totalFees = loanRepaymentScheduleModel.getFees() != null
                    ? loanRepaymentScheduleModel.getFees().add(totalFees)
                    : totalFees;
            totalPaidPrincipal = loanRepaymentScheduleModel.getPrincipalPaid() != null
                    ? loanRepaymentScheduleModel.getPrincipalPaid().add(totalPaidPrincipal)
                    : totalPaidPrincipal;
            totalPaidInterest = loanRepaymentScheduleModel.getInterestPaid() != null
                    ? loanRepaymentScheduleModel.getInterestPaid().add(totalPaidInterest)
                    : totalPaidInterest;
            totalPaidFees = loanRepaymentScheduleModel.getFeesPaid() != null
                    ? loanRepaymentScheduleModel.getFeesPaid().add(totalPaidFees)
                    : totalPaidFees;
            totalAccuredPenalty = loanRepaymentScheduleModel.getPenalty() != null
                    ? loanRepaymentScheduleModel.getPenalty().add(totalAccuredPenalty)
                    : totalAccuredPenalty;
            totalLoanRepaymentAmount = loanRepaymentScheduleModel.getTotalAmount() != null
                    ? loanRepaymentScheduleModel.getTotalAmount().add(totalLoanRepaymentAmount)
                    : totalLoanRepaymentAmount;

            if (List.of(LoanRepaymentStatus.PARTIALLY_PAID, LoanRepaymentStatus.LATE, LoanRepaymentStatus.DUE)
                    .contains(loanRepaymentScheduleModel.getPaymentStatus())) {
                totalPastDueObligationAmount = totalPastDueObligationAmount
                        .add(getTotalAmountOfPastDueObligation(loanRepaymentScheduleModel));

            }

            LoanRepaymentScheduleDto loanRepaymentScheduleDto = new LoanRepaymentScheduleDto();
            loanRepaymentScheduleDto.setDueDate(loanRepaymentScheduleModel.getDueDate());
            loanRepaymentScheduleDto.setTotalAmount(loanRepaymentScheduleModel.getTotalAmount());
            loanRepaymentScheduleDto.setPrincipal(loanRepaymentScheduleModel.getPrincipal());
            loanRepaymentScheduleDto.setInterest(loanRepaymentScheduleModel.getInterest());
            loanRepaymentScheduleDto.setPaymentStatus(loanRepaymentScheduleModel.getPaymentStatus());
            loanRepaymentScheduleDto.setCreatedBy(loanRepaymentScheduleModel.getCreatedBy());
            loanRepaymentScheduleDto.setCreatedById(loanRepaymentScheduleModel.getCreatedById());
            loanRepaymentScheduleDto.setDateCreated(loanRepaymentScheduleModel.getDateCreated());
            loanRepaymentScheduleDto.setLastModifiedBy(loanRepaymentScheduleModel.getLastModifiedBy());
            loanRepaymentScheduleDto.setLastModifiedById(loanRepaymentScheduleModel.getLastModifiedById());
            loanRepaymentScheduleDto.setLastModifiedDate(loanRepaymentScheduleModel.getLastModifiedDate());
            loanRepaymentScheduleDto.setLoanId(loanRepaymentScheduleModel.getLoanId());
            loanRepaymentScheduleDto.setCurrency(loanRepaymentScheduleModel.getCurrency());
            loanRepaymentScheduleDto.setTenantId(loanRepaymentScheduleModel.getTenantId());
            loanRepaymentScheduleDto.setGracePeriod(loanRepaymentScheduleModel.getGracePeriod());
            loanRepaymentScheduleDto.setDateFullyPaid(loanRepaymentScheduleDto.getDateFullyPaid());
            loanRepaymentScheduleDto.setOpeningPrincialBalance(loanRepaymentScheduleModel.getOpeningPrincipalBalance());
            loanRepaymentScheduleDto
                    .setOutstandingPrincialBalance(loanRepaymentScheduleModel.getOutstandingPrincipalBalance());
            BigDecimal outStandingFeesBalance = loanRepaymentScheduleModel.getFees() == null ? BigDecimal.ZERO
                    : loanRepaymentScheduleModel.getFees()
                    .subtract(loanRepaymentScheduleModel.getFeesPaid() == null ? BigDecimal.ZERO
                            : loanRepaymentScheduleModel.getFeesPaid());
            BigDecimal outStandingInterestBalance = loanRepaymentScheduleModel.getInterest() == null ? BigDecimal.ZERO
                    : loanRepaymentScheduleModel.getInterest()
                    .subtract(loanRepaymentScheduleModel.getInterestPaid() == null ? BigDecimal.ZERO
                            : loanRepaymentScheduleModel.getInterestPaid());
            BigDecimal outStandingPenaltyBalance = loanRepaymentScheduleModel.getPenalty() == null ? BigDecimal.ZERO
                    : loanRepaymentScheduleModel.getPenalty()
                    .subtract(loanRepaymentScheduleModel.getPenaltyPaid() == null ? BigDecimal.ZERO
                            : loanRepaymentScheduleModel.getPenaltyPaid());
            loanRepaymentScheduleDto.setOutstandingFeesBalance(outStandingFeesBalance);
            loanRepaymentScheduleDto.setOutstandingInterestBalance(outStandingInterestBalance);
            loanRepaymentScheduleDto.setOutstandingPenaltyBalance(outStandingPenaltyBalance);
            loanRepaymentScheduleDto.setDeferredInterest(loanRepaymentScheduleModel.getDeferredInterest());
            loanRepaymentScheduleDto.setPeriodsInDay(loanRepaymentScheduleModel.getPeriodsInDay());

            if(loan.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE) &&  loan.getIsMoratoriumReq()
                    && loanRepaymentScheduleDto.getPrincipal() != null && loanRepaymentScheduleDto.getPrincipal().compareTo(BigDecimal.ZERO) == 0) {
                loanRepaymentScheduleDto.setTotalOutstandingBalance(loanRepaymentScheduleModel.getOutstandingPrincipalBalance());
            } else {
                loanRepaymentScheduleDto.setTotalOutstandingBalance(
                        handleNullPointer(loanRepaymentScheduleModel != null && loanRepaymentScheduleModel.getOutstandingPrincipalBalance() != null ?
                                loanRepaymentScheduleModel.getOutstandingPrincipalBalance() : null).add(outStandingFeesBalance)
                                .add(outStandingInterestBalance).add(outStandingPenaltyBalance));
            }
            loanRepaymentScheduleDtoList.add(loanRepaymentScheduleDto);
        }

        totalOutstandingPrincipal = totalPrincipal.subtract(totalPaidPrincipal);
        totalOutstandingInterest = totalInterest.subtract(totalPaidInterest);

        LoanRepaymentScheduleResponseDto loanRepaymentScheduleResponseDto = new LoanRepaymentScheduleResponseDto();
        loanRepaymentScheduleResponseDto.setTotalAccuredInterest(roundBigDecimalAmount(totalAccuredInterest));
        loanRepaymentScheduleResponseDto.setTotalFees(roundBigDecimalAmount(totalFees));
        loanRepaymentScheduleResponseDto.setTotalPaidPrincipal(roundBigDecimalAmount(totalPaidPrincipal));
        loanRepaymentScheduleResponseDto.setTotalPaidInterest(roundBigDecimalAmount(totalPaidInterest));
        loanRepaymentScheduleResponseDto.setTotalPaidFees(roundBigDecimalAmount(totalPaidFees));
        loanRepaymentScheduleResponseDto.setTotalOutstandingPrincipal(roundBigDecimalAmount(totalOutstandingPrincipal));
        loanRepaymentScheduleResponseDto.setTotalOutstandingInterest(roundBigDecimalAmount(totalOutstandingInterest));
        loanRepaymentScheduleResponseDto.setTotalOutstandingLoanAmount(roundBigDecimalAmount(
                totalOutstandingPrincipal.add(totalFees).add(totalAccuredInterest).add(totalAccuredPenalty)));
        loanRepaymentScheduleResponseDto.setTotalOutstandingFees(roundBigDecimalAmount(totalOutstandingFees));
        loanRepaymentScheduleResponseDto.setTotalAccuredPenalty(roundBigDecimalAmount(totalAccuredPenalty));
        loanRepaymentScheduleResponseDto.setTotalLoanRepaymentAmount(roundBigDecimalAmount(totalLoanRepaymentAmount));
        loanRepaymentScheduleResponseDto.setDaysInArrears(daysInArrears);
        loanRepaymentScheduleResponseDto.setPastDueObligationAmount(totalPastDueObligationAmount);
        loanRepaymentScheduleResponseDto.setSchedule(loanRepaymentScheduleDtoList);
        loanRepaymentScheduleResponseDto.setGracePeriod(
                loan.getIsGraceReq() ? String.format("%s %s", loan.getGraceValue(), loan.getGracePeriod().name())
                        : "0 DAYS");
        return loanRepaymentScheduleResponseDto;
    }

    private BigDecimal getTotalAmountOfPastDueObligation(LoanRepaymentScheduleModel loanRepaymentScheduleModel) {
        BigDecimal totalPastDueObligation = BigDecimal.ZERO;

        totalPastDueObligation = loanRepaymentScheduleModel.getPrincipal() != null
                ? loanRepaymentScheduleModel.getPrincipal()
                .subtract(loanRepaymentScheduleModel.getPrincipalPaid() == null ? BigDecimal.ZERO
                        : loanRepaymentScheduleModel.getPrincipalPaid())
                .add(totalPastDueObligation)
                : totalPastDueObligation;
        totalPastDueObligation = loanRepaymentScheduleModel.getInterest() != null
                ? loanRepaymentScheduleModel.getInterest()
                .subtract(loanRepaymentScheduleModel.getInterestPaid() == null ? BigDecimal.ZERO
                        : loanRepaymentScheduleModel.getInterestPaid())
                .add(totalPastDueObligation)
                : totalPastDueObligation;
        totalPastDueObligation = loanRepaymentScheduleModel.getFees() != null
                ? loanRepaymentScheduleModel.getFees()
                .subtract(loanRepaymentScheduleModel.getFeesPaid() == null ? BigDecimal.ZERO
                        : loanRepaymentScheduleModel.getFeesPaid())
                .add(totalPastDueObligation)
                : totalPastDueObligation;
        totalPastDueObligation = loanRepaymentScheduleModel.getPenalty() != null
                ? loanRepaymentScheduleModel.getPenalty()
                .subtract(loanRepaymentScheduleModel.getPenaltyPaid() == null ? BigDecimal.ZERO
                        : loanRepaymentScheduleModel.getPenaltyPaid())
                .add(totalPastDueObligation)
                : totalPastDueObligation;
        return totalPastDueObligation;
    }

    private void updateLoanRepaymentSchedule(UUID loanId, LoanRepaymentScheduleDto[] loanRepaymentSchedule,
                                             LoanModel loanDetails, LocalDate startDate, boolean moveAccrualsToNewSchedule) {

        // get all accured interest
        if (moveAccrualsToNewSchedule) {
            BigDecimal totalInterestOnLoan = this.loanRepaymentScheduleRepository.getAccruedInterestSum(loanId);
            loanRepaymentSchedule[0].setAccuredInterest(totalInterestOnLoan);
        } else {
            loanRepaymentSchedule[0].setAccuredInterest(BigDecimal.ZERO);
        }

        // empty old loan schedule
        this.loanRepaymentScheduleRepository.deleteByLoanId(loanId);

        for (LoanRepaymentScheduleDto LoanRepaymentScheduleDto : loanRepaymentSchedule) {

            LoanRepaymentScheduleModel loanRepaymentScheduleModel = new LoanRepaymentScheduleModel();
            loanRepaymentScheduleModel.setGracePeriod(LoanRepaymentScheduleDto.getGracePeriod());
            loanRepaymentScheduleModel.setDueDate(LoanRepaymentScheduleDto.getDueDate());
            loanRepaymentScheduleModel.setTotalAmount(LoanRepaymentScheduleDto.getTotalAmount());
            loanRepaymentScheduleModel.setPrincipal(LoanRepaymentScheduleDto.getPrincipal());
            loanRepaymentScheduleModel.setInterest(LoanRepaymentScheduleDto.getInterest());
            loanRepaymentScheduleModel.setPaymentStatus(LoanRepaymentScheduleDto.getPaymentStatus());
            loanRepaymentScheduleModel.setCreatedBy(LoanRepaymentScheduleDto.getCreatedBy());
            loanRepaymentScheduleModel.setCreatedById(LoanRepaymentScheduleDto.getCreatedById());
            loanRepaymentScheduleModel.setDateCreated(LoanRepaymentScheduleDto.getDateCreated());
            loanRepaymentScheduleModel.setLastModifiedBy(LoanRepaymentScheduleDto.getLastModifiedBy());
            loanRepaymentScheduleModel.setLastModifiedById(LoanRepaymentScheduleDto.getLastModifiedById());
            loanRepaymentScheduleModel.setLastModifiedDate(LoanRepaymentScheduleDto.getLastModifiedDate());
            loanRepaymentScheduleModel.setLoanId(LoanRepaymentScheduleDto.getLoanId());
            loanRepaymentScheduleModel.setCurrency(LoanRepaymentScheduleDto.getCurrency());
            loanRepaymentScheduleModel.setTenantId(LoanRepaymentScheduleDto.getTenantId());
            loanRepaymentScheduleModel.setOpeningPrincipalBalance(LoanRepaymentScheduleDto.getOpeningPrincialBalance());
            loanRepaymentScheduleModel
                    .setOutstandingPrincipalBalance(LoanRepaymentScheduleDto.getOutstandingPrincialBalance());
            loanRepaymentScheduleModel.setInterestAccrued(LoanRepaymentScheduleDto.getAccuredInterest());
            this.loanRepaymentScheduleRepository.save(loanRepaymentScheduleModel);

            if (loanDetails.getIsMoratoriumReq()) {
                loanDetails.setMoratoriumExpiryDate(startDate);
                this.loanRepository.save(loanDetails);
            }
        }

    }

    private int calculateDaysInArrears(LoanModel loan) {
        Optional<LoanRepaymentScheduleModel> optionalOldestDueUnpaidSchedule = loanRepaymentScheduleRepository
                .findOldestDueUnpaidSchedule(loan.getLoanId(), LocalDate.now());

        return optionalOldestDueUnpaidSchedule.map(loanRepaymentScheduleModel -> (int) ChronoUnit.DAYS
                .between(loanRepaymentScheduleModel.getDueDate(), LocalDateTime.now())).orElse(0);
    }

    private LocalDate getRepayemntDueDate(LoanModel loanDetails, int i, LocalDate repaymentDate) {

        if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.CUSTOM)) {

            return switch (loanDetails.getCustomTenorDuration()) {
                case DAYS ->
                        Date.valueOf(repaymentDate.plusDays((long) i * loanDetails.getCustomTenor())).toLocalDate();
                case WEEKS ->
                        Date.valueOf(repaymentDate.plusWeeks((long) i * loanDetails.getCustomTenor())).toLocalDate();
                case MONTHS ->
                        Date.valueOf(repaymentDate.plusMonths((long) i * loanDetails.getCustomTenor())).toLocalDate();
                case QUARTERS ->
                        Date.valueOf(repaymentDate.plusMonths((long) i * loanDetails.getCustomTenor() * 3)).toLocalDate();
                case YEARS ->
                        Date.valueOf(repaymentDate.plusYears((long) i * loanDetails.getCustomTenor())).toLocalDate();
            };
        }
        return switch (loanDetails.getRepaymentFrequency()) {
            case DAILY -> Date.valueOf(repaymentDate.plusDays(i)).toLocalDate();
            case WEEKLY -> Date.valueOf(repaymentDate.plusWeeks(i)).toLocalDate();
            case MONTHLY -> Date.valueOf(repaymentDate.plusMonths(i)).toLocalDate();
            case QUARTERLY -> Date.valueOf(repaymentDate.plusMonths(i * 3L)).toLocalDate();
            case BI_ANNUALLY -> Date.valueOf(repaymentDate.plusMonths(i * 6L)).toLocalDate();
            case ANNUALLY -> Date.valueOf(repaymentDate.plusYears(i)).toLocalDate();
            default -> throw new IllegalArgumentException(
                    "Unsupported repayment frequency: " + loanDetails.getRepaymentFrequency());
        };
    }

    private int calculateGracePeriodAddition(LoanModel loanDetails) {
        try {
            ProductResponseDto productResponseDto = productDetails
                    .retrieveProductDetails(loanDetails.getProductId());
            return getGracePeriodInDays(productResponseDto);
        } catch (Exception e) {
            throw new BadRequestException("Error retrieving product details for Product ID: "
                    + loanDetails.getProductId());
        }
    }

    private int getPeriodInDays(Timestamp scheduledDate) {
        return (int) ChronoUnit.DAYS.between(LocalDate.now(), getLocalDate(scheduledDate));
    }
    private BigDecimal handleNullPointer(BigDecimal value){
        return value == null ? BigDecimal.ZERO : value;
    }


    private void validateThatUserHasTheRightAuthority(UserProfileDto userProfileDto, boolean isARequest) {
        log.info("validateThatUserHasTheRightAuthority | reviewSingleInterestRate | User permissions", userProfileDto.getPermissions());

        if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
            return;
        }

        log.info("validateThatUserHasTheRightAuthority | reviewSingleInterestRate | User permissions", userProfileDto.getPermissions());

        if (isARequest) {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(INTEREST_RATE_MODIFICATION_REQUEST_AUTHORITY)) {
                    return;
                }
            }
        } else {
            for (String permission : userProfileDto.getPermissions()) {
                if (permission.equals(INTEREST_RATE_MODIFICATION_REVIEW_AUTHORITY)) {
                    return;
                }
            }
        }

        throw new LoanLiquidationException("Access denied: insufficient permissions for this operation",
                HttpStatus.FORBIDDEN);
    }

    private LoanRequestModel buildAndPersistLoanRequestModel(LoanModel loanModel, UserProfileDto userProfileDto,
                                                             LoanRequestType loanRequestType, BigDecimal newInterestRate) {

        String creatorFullName = String.format("%s %s", userProfileDto.getFirstname(), userProfileDto.getLastname());
        LoanRequestModel loanRequestModel = modelMapper.map(loanModel, LoanRequestModel.class);
        loanRequestModel.setRequestId(null); //creates a new entry
        loanRequestModel.setLoanRequestType(loanRequestType);
        loanRequestModel.setCreatedBy(creatorFullName);
        loanRequestModel.setCreatedById(userProfileDto.getId());
        loanRequestModel.setStatus(LoanStatus.PENDING_APPROVAL);
        loanRequestModel.setIsLoanRequest(true);
        loanRequestModel.setApplicationStage(LoanActivityState.IN_REVIEW);
        loanRequestModel.setLastModifiedBy(creatorFullName);
        loanRequestModel.setLastModifiedById(userProfileDto.getId());
        loanRequestModel.setLastModifiedDate(getCurrentTimestamp());
        loanRequestModel.setType(InterestManagementType.INTEREST.name());
        //override the interest rate.with the new one
        loanRequestModel.setInterestRate(newInterestRate);
        return loanRequestRepository.save(loanRequestModel);
    }


    public ResponseStatusDto createResponseStatusDto() {
        ResponseStatusDto status = new ResponseStatusDto();
        status.setStatusDesc("Success");
        status.setStatusCode("0");
        return status;
    }

    private ResponseBodyWrapperDto<String> automaticallyApproveInterestRate(RequestReviewDto requestReviewDto) {
        return  reviewSingleInterestRate(requestReviewDto);
    }

    private LoanRequestModel getTheLoanRequest(RequestReviewDto requestReviewDto) {
        return  loanRequestRepository.findByRequestIdAndLoanRequestTypeAndStatus(requestReviewDto.getRequestId(),
                        LoanRequestType.INTEREST_RATE_MODIFICATION, LoanStatus.PENDING_APPROVAL)
                .orElseThrow(()-> new BadRequestException("There is no loan request pending for this loan"));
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

    //Single loan interest update
    @Transactional
    public ResponseBodyWrapperDto<String> updateSingleInterestRate(LoanInterestRateDto loanInterestRateDto){
        log.info("Starting interest rate update for loan account: {} - inside updateSingleInterestRate method", loanInterestRateDto.getLoanAccount());
        LoanModel loan = null;
        UserProfileDto userProfileDto = CommonUtil.getCurrentUserProfile();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        try{
            validateThatUserHasTheRightAuthority(userProfileDto, true);
            loan = fetchLoan(loanInterestRateDto.getLoanAccount());

            BigDecimal oldInterestRate = loan.getInterestRate();
            BigDecimal newInterestRate = loanInterestRateDto.getInterestRate();
            log.info("Changing interest rate from {} to {}", oldInterestRate, newInterestRate);

            LoanRequestModel loanRequestModel = buildAndPersistLoanRequestModel(loan, userProfileDto, LoanRequestType.INTEREST_RATE_MODIFICATION,
                    newInterestRate);
            // Validate new interest rate against product max limit
            validateMaxProductInterestLimitForSingleLoan(loan, newInterestRate);

            if (Boolean.TRUE.equals(userProfileDto.getIs_superuser())) {
                RequestReviewDto requestReviewDto = new RequestReviewDto();
                requestReviewDto.setApprovalStatus(LoanRequestReview.APPROVED);
                requestReviewDto.setRequestId(loanRequestModel.getRequestId());
                return automaticallyApproveInterestRate(requestReviewDto);
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Request interest rate modification from "+ oldInterestRate+ "to "+ newInterestRate, "", "", "", loan.getLoanId().toString(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(),  "INTEREST RATE MODIFICATION REQUEST",
                    "Interest rate modification request initiated by "+ userProfileDto.getFirstname(), userProfileDto,
                    "REVIEW", loanActivityRepository);

            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), "Interest rate change request created Successfully");

        }catch (Exception ex){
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

    @Transactional
    public ResponseBodyWrapperDto<String> reviewSingleInterestRate(RequestReviewDto requestReviewDto){
        log.info("Starting interest rate update review for loan request id: {} - inside reviewSingleInterestRate method",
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

                log.info("Starting Rejection of interest rate update review for loan account: {} - " +
                        "inside reviewSingleInterestRate method | rejecting interest rate change", request.getLoanAccount());

                updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.CLOSED_REJECTED,
                        LoanActivityState.IN_ISSUE, userProfileDto);
                responseMessage = "Interest Rate Change Request Rejected.";
                loanActivityState = "REJECTED INTEREST RATE CHANGE REQUEST";
                loanActivityComment = "Rejected interest rate change by ";
                loanActivityNextAction = "REJECTED";

            } else if (requestReviewDto.getApprovalStatus().equals(LoanRequestReview.APPROVED)) {
                log.info("Starting Approval  of interest rate update review for loan account: {} - " +
                        "inside reviewSingleInterestRate method | Approving interest rate change", request.getLoanAccount());

                loan = loanRepository.findByLoanAccountNumber(request.getLoanAccount());

                if(loan != null){
                    updateLoanInterestRate(loan,  request.getInterestRate());
                }else{
                    throw new BadRequestException("loan not found for this request id");
                }

                log.info("inside updateSingleInterestRate method | Loan found for account: {}, Current Interest Rate: {}%",
                        loan.getLoanAccount(), request.getInterestRate());

                processRepaymentSchedule(loan);
                log.info("Finished processRepaymentSchedule for loan account: {}", loan.getLoanAccount());

                updateAndStoreLoanRequest(requestReviewDto.getRequestId(), LoanStatus.APPROVED,
                        LoanActivityState.APPROVED, userProfileDto);

                responseMessage = "Interest Rate Change Request approved.";
                loanActivityState = "APPROVED INTEREST RATE CHANGE";
                loanActivityComment = "Approved interest rate change by ";
                loanActivityNextAction = "APPROVED";

            }


            assert loan != null;
            systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "", "", LocalDateTime.now(),
                    "Review full loan liquidation", "", auditMetaInfoDto.getDebitAccountLedgers(),
                    auditMetaInfoDto.getCreditAccountLedgers(), loan.getLoanAccount(),
                    loan.getPrincipal().toString(), loan.getProductName(), loan.getCustomerNumber(), loan.getAcctNo(),
                    httpServletRequest);

            commonUtil.logLoanActivities(loan.getLoanId(), loanActivityState,
                    loanActivityComment + userProfileDto.getFirstname(), userProfileDto, loanActivityNextAction,
                    loanActivityRepository);
            return new ResponseBodyWrapperDto<>(createResponseStatusDto(), responseMessage);

        }catch (Exception ex){

            log.info(
                    "LoanLiquidationService | ReviewFullLoanLiquidation : Loan liquidation review failed | error message : {}",
                    ex.getMessage(), ex);
            try {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                        "", "", LocalDateTime.now(),
                        "Approved interest rate modification", "", auditMetaInfoDto.getDebitAccountLedgers(),
                        auditMetaInfoDto.getCreditAccountLedgers(),
                        loan == null ? "" : loan.getLoanAccount(), loan == null ? "" : loan.getPrincipal().toString(),
                        loan == null ? "" : loan.getProductName(), loan == null ? "" : loan.getCustomerNumber(),
                        loan == null ? "" : loan.getAcctNo(), httpServletRequest);
            } catch (Exception e) {
                log.info(
                        "LoanRepaymentScheduleService | reviewSingleInterestRate : An exception occurred while posting unsuccessful audit log | error message : {}",
                        e.getMessage(), e);
            }

            throw ex;
        }

    }

    private Optional<ProductModel> getProductForLoan(LoanModel loan) {
        return productRepository.findByIdAndIsActive(loan.getProductId());
    }

    private void validateMaxProductInterestLimitForSingleLoan(LoanModel loan, BigDecimal newInterestRate) {
        Optional<ProductModel> productOpt = getProductForLoan(loan);

        if (productOpt.isEmpty()) {
            String errorMessage = String.format("Product (ID: %s) is inactive or not found for loan account: %s",
                    loan.getProductId(), loan.getLoanAccount());
            log.warn(errorMessage);
            throw new BadRequestException(errorMessage);
        }

        ProductModel product = productOpt.get();
        log.info("Product data retrieved with max interest rate of: {}%", product.getMaxInterestRate());

        if(product.getMaxInterestRate() != null){
            if (isInterestRateExceedingLimit(newInterestRate, product.getMaxInterestRate())) {
                String errorMessage = String.format("Interest rate update failed for loan account: %s. New rate %.2f%% exceeds max allowed %.2f%% for product",
                        loan.getLoanAccount(), newInterestRate, product.getMaxInterestRate());
                log.warn(errorMessage);
                throw new BadRequestException(errorMessage);
            }
        }else {
            if (isInterestRateExceedingLimit(newInterestRate, BigDecimal.ZERO)) {
                String errorMessage = String.format("Interest rate update failed for loan account: %s. New rate %.2f%% exceeds max allowed %.2f%% for product",
                        loan.getLoanAccount(), newInterestRate, BigDecimal.ZERO);
                log.warn(errorMessage);
                throw new BadRequestException(errorMessage);
            }
        }
    }

    private boolean validateMaxProductInterestLimitForBulkLoan(LoanModel loan, BigDecimal newInterestRate){
        Optional<ProductModel> productOpt =  getProductForLoan(loan);

        if (productOpt.isEmpty()) {
            log.warn("Product (ID: {}) is inactive or not found for loan account: {}", loan.getProductId(), loan.getLoanAccount());
            return false;
        }
        ProductModel product = productOpt.get();
        log.info("Product data retrieved with max interest rate of: {}", product.getMaxInterestRate());

        if(product.getMaxInterestRate() != null){
            if (isInterestRateExceedingLimit(newInterestRate, product.getMaxInterestRate())) {
                log.warn("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(),newInterestRate, product.getMaxInterestRate());
                return false;
            }
        }else {
            if (isInterestRateExceedingLimit(newInterestRate, BigDecimal.ZERO)) {
                log.warn("Interest rate update failed for loan account: {}. New rate {}% exceeds max allowed {}% for product",
                        loan.getLoanAccount(),newInterestRate, BigDecimal.ZERO);
                return false;
            }
        }
        return  true;
    }

    private boolean isInterestRateExceedingLimit(BigDecimal newRate, BigDecimal maxRate) {
        return newRate.compareTo(maxRate) > 0;
    }

    private LoanModel fetchLoan(String loanAccount) {
        return loanRepository.findByLoanAccountAndStatus(loanAccount, LoanStatus.DISBURSED )
                .orElseThrow(()-> new NotFoundException("Loan account not found or not in DISBURSED status: " +loanAccount));
    }

    private void updateLoanInterestRate(LoanModel loan, BigDecimal newInterestRate) {
        loan.setInterestRate(newInterestRate);
        loanRepository.save(loan);
        log.info("Updated interest rate for loan account: {} to {}%", loan.getLoanAccount(), newInterestRate);
    }

    private void processRepaymentSchedule(LoanModel loan) {
        LocalDate recalculationStartDate = LocalDate.now();
        int page = 0;
        int pageSize = 100; // Set batch size
        Page<LoanRepaymentScheduleModel> schedulesPage;

        do {
            // Fetch schedules in paginated batches
            schedulesPage = loanRepaymentScheduleRepository.findUnpaidSchedulesByLoanIdPaged(
                    loan.getLoanId(), recalculationStartDate, PageRequest.of(page, pageSize)
            );

            List<LoanRepaymentScheduleModel> schedulesToUpdate = schedulesPage.getContent();

            log.info("{} schedules selected for recalculation for loan account: {}",
                    schedulesToUpdate.size(), loan.getLoanAccount());

            if (schedulesToUpdate.isEmpty()) {
                log.info("No schedules to update for loan account: {}", loan.getLoanAccount());
                break;
            }

            updateSchedules(schedulesToUpdate, loan.getInterestRate(), loan);
            log.info("{} schedules selected for recalculation for loan account: {}", schedulesToUpdate.size(), loan.getLoanAccount());
            page++;
        } while (!schedulesPage.isLast());
    }

    private void updateSchedules(List<LoanRepaymentScheduleModel> schedules, BigDecimal interestRate, LoanModel loan) {
        List<LoanRepaymentScheduleModel> newSchedules = new ArrayList<>();

        if(loan.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)){
            EffectiveLoanDetailsDto effectiveRate = getEffectiveLoanDetails(loan, true, false);

//            BigDecimal effectiveRate = interestRate.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            BigDecimal previousOutstandingPrincipal = loanRepaymentScheduleRepository
                    .findLastOutstandingPrincipalBefore(loan.getLoanId(), schedules.get(0).getDueDate())
                    .orElseGet(() -> {
                        BigDecimal fallbackValue = schedules.isEmpty() || schedules.get(0).getOutstandingPrincipalBalance() == null
                                ? BigDecimal.ZERO
                                : schedules.get(0).getOutstandingPrincipalBalance();
                        log.warn("Using fallback Outstanding Principal Balance: {}", fallbackValue);
                        return fallbackValue;
                    });
            log.info("Previous Outstanding Principal Balance: {} | opening principal balance:{}", previousOutstandingPrincipal,
                    schedules.get(0).getOpeningPrincipalBalance());

//            BigDecimal firstInstallmentInterest = previousOutstandingPrincipal.multiply(effectiveRate)
//                    .divide(BigDecimal.valueOf(schedules.size()), 2, RoundingMode.HALF_UP);
            BigDecimal firstInstallmentInterest = previousOutstandingPrincipal.multiply(effectiveRate.getPeriodRate());
            BigDecimal firstTotalAmount = schedules.get(0).getPrincipal().add(firstInstallmentInterest); // First Total Amount

            log.info("Period rate or effective rate used: {}", effectiveRate.getPeriodRate());

            log.info("First Installment Interest: {}, First Total Amount: {}", firstInstallmentInterest, firstTotalAmount);

            for (int i = 0; i < schedules.size(); i++) {
                LoanRepaymentScheduleModel schedule = schedules.get(i);
                schedule.setDeleted(true);
                log.info("Marked Schedule ID: {} as deleted", schedule.getId());

                BigDecimal installmentInterest;
                if (i == 0) {
                    installmentInterest = firstInstallmentInterest; // First iteration uses the calculated interest
                } else {
                    installmentInterest = firstTotalAmount.subtract(schedule.getPrincipal());
                }

                //create new schedule
                LoanRepaymentScheduleModel newSchedule = createNewSchedule(schedule, firstTotalAmount, installmentInterest);

                log.info("Updating schedule ID: {}, Principal: {}, New Interest: {}, New Total Amount: {}, previousOutstandingPrincipal: {}",
                        schedule.getId(), schedule.getPrincipal(), installmentInterest, firstTotalAmount, previousOutstandingPrincipal);

                newSchedules.add(newSchedule);

            }

        }else {
            BigDecimal effectiveRate = interestRate.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            schedules.forEach(schedule -> {
                schedule.setDeleted(true);
                log.info("Marked Schedule ID: {} as deleted", schedule.getId());

                //create new schedule
                BigDecimal installmentInterest = loan.getPrincipal().multiply(effectiveRate).divide(BigDecimal.valueOf(loan.getTenorValue()), 2, RoundingMode.HALF_UP);

                BigDecimal totalAmount = schedule.getPrincipal().add(installmentInterest);

                //create new schedule
                LoanRepaymentScheduleModel newSchedule = createNewSchedule(schedule, totalAmount, installmentInterest);

                log.info("Updating schedule ID: {}, Principal: {}, New Interest: {}, New Total Amount: {}",
                        schedule.getId(), schedule.getPrincipal(), installmentInterest, totalAmount);

                newSchedules.add(newSchedule);
            });

        }

        loanRepaymentScheduleRepository.saveAll(schedules);
        loanRepaymentScheduleRepository.saveAll(newSchedules);
        log.info("Successfully saved {} new schedules and updated old schedules.", newSchedules.size());
    }

    private LoanRepaymentScheduleModel createNewSchedule(LoanRepaymentScheduleModel schedule, BigDecimal totalAmount, BigDecimal interest) {
        LoanRepaymentScheduleModel newSchedule = new LoanRepaymentScheduleModel();
        newSchedule.setGracePeriod(schedule.getGracePeriod());
        newSchedule.setDueDate(schedule.getDueDate());
        newSchedule.setTotalAmount(totalAmount);
        newSchedule.setPrincipal(schedule.getPrincipal());
        newSchedule.setInterest(interest);
        newSchedule.setOutstandingPrincipalBalance(schedule.getOutstandingPrincipalBalance());
        newSchedule.setOpeningPrincipalBalance(schedule.getOpeningPrincipalBalance());
        newSchedule.setPaymentStatus(schedule.getPaymentStatus());
        newSchedule.setCreatedBy(schedule.getCreatedBy());
        newSchedule.setCreatedById(schedule.getCreatedById());
        newSchedule.setDateCreated(schedule.getDateCreated());
        newSchedule.setLastModifiedBy(schedule.getLastModifiedBy());
        newSchedule.setLastModifiedById(schedule.getLastModifiedById());
        newSchedule.setLastModifiedDate(LocalDateTime.now());
        newSchedule.setLoanId(schedule.getLoanId());
        newSchedule.setCurrency(schedule.getCurrency());
        newSchedule.setTenantId(schedule.getTenantId());
        newSchedule.setDeleted(false);

        return newSchedule;
    }

    private void logInterestRateHistory(LoanModel loan, BigDecimal oldInterestRate) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        InterestRateHistoryModel history = new InterestRateHistoryModel();
        history.setLoanId(loan.getLoanId());
        history.setOldRate(oldInterestRate);
        history.setNewRate(loan.getInterestRate());
        history.setInitiatedBy(userProfile.getFirstname());
        history.setCreatedTime(LocalDateTime.now());
        interestRateHistoryRepository.save(history);
        log.info("Logged interest rate change for loan account: {}", loan.getLoanAccount());
    }

    //Bulk upload
    @Transactional
    public List<LoanInterestRateDto> updateBulkLoanInterestRates(MultipartFile file) throws IOException {
        List <LoanInterestRateDto> result = ExcelProcessingUtil.convertExcelRows(file);
        if(result == null || result.isEmpty()){
            log.error("No loan interest rate updates provided");
            throw new ExcelProcessingException("No loan interest rate updates provided");
        }
        processBulkInterestRate(result);
        return result;
    }

    @Transactional
    @Async
    public void processBulkInterestRate(List<LoanInterestRateDto> loanInterestRateDtos){

        List<String> loanAccounts = loanInterestRateDtos.stream()
                .map(LoanInterestRateDto::getLoanAccount)
                .distinct()
                .toList();
        List<LoanModel> loans = fetchLoansByAccountNumbers(loanAccounts);

        Map<String, LoanModel> loanMap = loans.stream()
                .collect(Collectors.toMap(LoanModel::getLoanAccount, loan -> loan));

        for (LoanInterestRateDto loanInterestRateDto : loanInterestRateDtos) {
            LoanModel loan = loanMap.get(loanInterestRateDto.getLoanAccount());

            if (loan == null) {
                log.error("Loan account {} not found or not in DISBURSED status, skipping.", loanInterestRateDto.getLoanAccount());
                continue;  // Skip this loan if not found
            }

            // Validate interest rate limit and only proceed if valid
            if (!validateMaxProductInterestLimitForBulkLoan(loan, loanInterestRateDto.getInterestRate())) {
                log.warn("Skipping loan account {} due to interest rate validation failure.", loan.getLoanAccount());
                continue;
            }
            processAndLogInterestRateUpdate(loan, loanInterestRateDto);
        }
        log.info("Bulk interest rate update completed for {} loan accounts", loanInterestRateDtos.size());

    }

    private List<LoanModel> fetchLoansByAccountNumbers(List<String> loanAccounts) {
        return loanRepository.findByLoanAccountInAndStatus(loanAccounts, LoanStatus.DISBURSED);
    }


    private void processAndLogInterestRateUpdate(LoanModel loan, LoanInterestRateDto loanInterestRateDto) {
        log.info("Processing interest rate update for loan account: {}", loanInterestRateDto.getLoanAccount());

        BigDecimal oldInterestRate = loan.getInterestRate();
        updateLoanInterestRate(loan, loanInterestRateDto.getInterestRate());
        log.info("Loan found for account: {}, Current Interest Rate: {}%, old interest rate {}%", loan.getLoanAccount(), loan.getInterestRate(), oldInterestRate);

        processRepaymentSchedule(loan);
//        logInterestRateHistory(loan, oldInterestRate);
        log.info("Logged interest rate change for loan account: {}", loan.getLoanAccount());
    }

}
package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.PricingConfiguration;
import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.enums.MoratoriumTypeEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.lms.LoanRequestModel;
import com.bazaratech.seabaas.model.lms.LoanTranchModel;
import com.bazaratech.seabaas.repository.lms.InterestRateHistoryRepository;
import com.bazaratech.seabaas.repository.lms.LoanActivityRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.LoanRequestRepository;
import com.bazaratech.seabaas.repository.lms.LoanTranchRepository;
import com.bazaratech.seabaas.repository.lms.ProductRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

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
public class LoanRepaymentScheduleServiceV1 {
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
    public LoanRepaymentScheduleServiceV1(LoanRepository loanRepository,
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


    public List<LoanRepaymentScheduleDto> generateLoanRepaymentSchedule(UUID loanId,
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
                return List.of(new LoanRepaymentScheduleDto[0]);
            }
            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                    || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            if (loanDetails.isTranchedDisbursementEnabled()) {

                List<LoanTranchModel> tranches = loanTranchRepository.findAllByLoanId(loanId);

                if (tranches == null || tranches.isEmpty()) {
                    log.info("No tranches found for loan with loan ID {}", loanId);
                    return List.of(new LoanRepaymentScheduleDto[0]);
                } else {

                    BigDecimal[] totalDisbursedAmount = {BigDecimal.ZERO};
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
                return List.of(new LoanRepaymentScheduleDto[0]);
            }
            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                    || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            if (loanDetails.isTranchedDisbursementEnabled()) {

                List<LoanTranchModel> tranches = loanTranchRepository.findAllByRequestId(loanId);

                if (tranches == null || tranches.isEmpty()) {
                    log.info("No tranches found for loan with loan request ID {}", loanId);
                    return List.of(new LoanRepaymentScheduleDto[0]);
                } else {

                    BigDecimal[] totalDisbursedAmount = {BigDecimal.ZERO};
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

    public List<LoanRepaymentScheduleDto> generateLoanRepaymentSchedule(LoanModel loanDetails,
                                                                        Boolean isLoanRequest,
                                                                        Boolean isLoanModification,
                                                                        Boolean isPartialLiquidation,
                                                                        Boolean moveAccrualsToNewSchedule,
                                                                        BigDecimal totalDisbursedAmount) {


        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        LocalDate startDate = LocalDate.now();
        BigDecimal loanPrincipal = loanDetails.getPrincipal();

        if (isPartialLiquidation && !isLoanModification) {
            startDate = loanDetails.getRepaymentStartDate();
            if (loanDetails.getMoratoriumType() == null) {
                loanDetails.setMoratoriumType(MoratoriumTypeEnum.None);
            }
        }
        if (!isPartialLiquidation && !isLoanModification && "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())) {
            startDate = loanDetails.getRepaymentStartDate();
        }

        if (loanDetails.isTranchedDisbursementEnabled()) {
            loanPrincipal = totalDisbursedAmount;
        }

        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();


        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {
            schedule = processFixedPayment(loanDetails, startDate, loanPrincipal);
        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {
            schedule = processFixedReducing(loanDetails, startDate, loanPrincipal);
        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {
            schedule = processBulletRePayment(loanDetails, startDate, loanPrincipal);
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                    "", "", LocalDateTime.now(),
                    "Generate repayment schedule", "", "", "",
                    loanDetails.getLoanAccount(), loanDetails.getPrincipal().toString(),
                    loanDetails.getProductName(), loanDetails.getCustomerNumber(), loanDetails.getAcctNo(),
                    httpServletRequest);

            if (!isLoanRequest) {
                updateLoanRepaymentSchedule(loanDetails.getLoanId(), schedule, loanDetails,
                        startDate, moveAccrualsToNewSchedule);
            }

            return schedule;
        }

        return schedule;

    }


    private List<LoanRepaymentScheduleDto> processFixedPayment(LoanModel loanDetails, LocalDate startDate, BigDecimal loanPrincipal) {
        if (loanDetails.getRepaymentPattern() == null ||
                loanDetails.getRepaymentFrequency() == null ||
                loanDetails.getTenorValue() == 0 ||
                loanDetails.getTenorPeriod() == null) {
            throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
        }

        // Get product details
        ProductResponseDto product = getProduct(loanDetails);
        int years = getComputeDays(product);

        // Initialize parameters
        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name()) ? loanDetails.getCustomTenor() : 1;
        String intervalUnit = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name()) ? loanDetails.getCustomTenorDuration().name()
                : loanDetails.getRepaymentFrequency().name();

        BigDecimal ratePerAnnum = loanDetails.getInterestRate().divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        BigDecimal dailyRate = ratePerAnnum.divide(BigDecimal.valueOf(years), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN); // Account for leap years

        // Calculate moratorium details
        long moratoriumDays = 0;
        boolean hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq()) &&
                loanDetails.getMoratoriumValue() != null &&
                loanDetails.getMoratoriumPeriod() != null;

        if (hasMoratorium) {
            String moratoriumUnit = loanDetails.getMoratoriumPeriod().toUpperCase();
            int moratoriumValue = loanDetails.getMoratoriumValue();

            moratoriumDays = switch (moratoriumUnit) {
                case "DAYS" -> moratoriumValue;
                case "WEEKS" -> (long) moratoriumValue * CommonUtil.DAYS_IN_WEEK;
                case "MONTHS" -> ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.now().plusMonths(moratoriumValue));
                case "YEARS" -> ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.now().plusYears(moratoriumValue));
                default -> throw new IllegalArgumentException("Invalid moratorium unit: " + moratoriumUnit);
            };
        }

        boolean moratoriumIncluded = hasMoratorium &&
                loanDetails.getMoratoriumDuration() != null &&
                MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());

        // Calculate total periods based on original tenor
        int totalPeriods = calculateTotalRepaymentPeriods(
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(), years);

        // Initialize schedule
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();


        // Handle non-included moratorium (extends tenor)
        if (hasMoratorium && !moratoriumIncluded) {
            LocalDate moratoriumEndDate = startDate.plusDays(moratoriumDays);
            LoanRepaymentScheduleDto moratoriumDto = createScheduleDto(loanDetails, moratoriumEndDate);
            BigDecimal moratoriumInterest = loanPrincipal.multiply(dailyRate)
                    .multiply(BigDecimal.valueOf(moratoriumDays))
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            moratoriumDto.setPrincipal(BigDecimal.ZERO);
            moratoriumDto.setInterest(moratoriumInterest);
            moratoriumDto.setTotalAmount(moratoriumInterest);
            moratoriumDto.setOutstandingInterestBalance(loanPrincipal);
            schedule.add(moratoriumDto);
            startDate = moratoriumEndDate;
        }

        // Calculate total loan duration in days
        long totalLoanDays = switch (loanDetails.getTenorPeriod().name().toUpperCase()) {
            case "DAYS" -> loanDetails.getTenorValue();
            case "WEEKS" -> loanDetails.getTenorValue() * CommonUtil.DAYS_IN_WEEK;
            case "MONTHS" -> ChronoUnit.DAYS.between(startDate, startDate.plusMonths(loanDetails.getTenorValue()));
            case "YEARS" -> ChronoUnit.DAYS.between(startDate, startDate.plusYears(loanDetails.getTenorValue()));
            default -> throw new IllegalArgumentException("Invalid tenor period");
        };

        // Adjust for moratorium if included
        long effectiveLoanDays = moratoriumIncluded ? totalLoanDays - moratoriumDays : totalLoanDays;
        if (effectiveLoanDays <= 0) {
            throw new IllegalArgumentException("Moratorium period exceeds loan tenor");
        }

        // Precompute due dates and period lengths
        List<LocalDate> dueDates = new ArrayList<>();
        List<Long> periodDays = new ArrayList<>();
        List<Long> effectiveDays = new ArrayList<>();
        LocalDate currentDate = startDate;

        for (int i = 0; i < totalPeriods; i++) {
            LocalDate dueDate = calculateDueDate(currentDate, intervalUnit, 1, interval, intervalUnit);
            dueDates.add(dueDate);
            long days = ChronoUnit.DAYS.between(currentDate, dueDate);
            periodDays.add(days);
            effectiveDays.add(days);
            currentDate = dueDate;
        }
        // Process moratorium for included case
        long remainingMoratoriumDays = hasMoratorium && moratoriumIncluded ? moratoriumDays : 0;
        int skippedPeriods = 0;
        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));

        if (remainingMoratoriumDays > 0) {
            for (int i = 0; i < totalPeriods && remainingMoratoriumDays > 0; i++) {
                if (remainingMoratoriumDays >= periodDays.get(i)) {
                    skipPeriod.set(i, true);
                    skippedPeriods++;
                    remainingMoratoriumDays -= periodDays.get(i);
                    effectiveDays.set(i, 0L);
                } else {
                    effectiveDays.set(i, periodDays.get(i) - remainingMoratoriumDays);
                    remainingMoratoriumDays = 0;
                }
            }
        }

        // Calculate interest based on effective loan days
        BigDecimal totalInterest = loanPrincipal
                .multiply(dailyRate)
                .multiply(BigDecimal.valueOf(totalLoanDays))
                .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);


        BigDecimal outstandingPrincipal = loanPrincipal;

        long totalEffectiveDays = effectiveDays.stream().mapToLong(Long::longValue).sum();


        for (int i = 0; i < totalPeriods; i++) {
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i));

            if (skipPeriod.get(i)) {
                dto.setPrincipal(BigDecimal.ZERO);
                dto.setInterest(BigDecimal.ZERO);
                dto.setTotalAmount(BigDecimal.ZERO);
            } else {
                long days = effectiveDays.get(i);

                BigDecimal principalForPeriod = totalEffectiveDays > 0
                        ? loanPrincipal.multiply(BigDecimal.valueOf(days))
                        .divide(BigDecimal.valueOf(totalEffectiveDays), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN)
                        : BigDecimal.ZERO;

                BigDecimal interestForPeriod = totalEffectiveDays > 0
                        ? totalInterest.multiply(BigDecimal.valueOf(days))
                        .divide(BigDecimal.valueOf(totalEffectiveDays), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN)
                        : BigDecimal.ZERO;

                dto.setPrincipal(principalForPeriod);
                dto.setInterest(interestForPeriod);
                dto.setTotalAmount(principalForPeriod.add(interestForPeriod));

                outstandingPrincipal = outstandingPrincipal.subtract(principalForPeriod);
            }

            dto.setOutstandingInterestBalance(outstandingPrincipal.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
            schedule.add(dto);
        }
        return schedule;
    }


    private List<LoanRepaymentScheduleDto> processFixedReducing(LoanModel loanDetails, LocalDate startDate, BigDecimal loanPrincipal) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();

        ProductResponseDto product = getProduct(loanDetails);
        int years  = getComputeDays(product);

        // Initial setup
        BigDecimal ratePerAnnum = loanDetails.getInterestRate().divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        BigDecimal dailyRate = ratePerAnnum.divide(BigDecimal.valueOf(years), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getCustomTenor()
                : 1;
        String intervalUnit = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getCustomTenorDuration().name()
                : loanDetails.getRepaymentFrequency().name();

        int totalPeriods = calculateTotalRepaymentPeriods(
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(), years);


        // Calculate period dates and days
        List<LocalDate> dueDates = new ArrayList<>();
        List<Long> periodDays = new ArrayList<>();
        List<Long> effectiveDays = new ArrayList<>();
        LocalDate currentDate = startDate;

        for (int i = 0; i < totalPeriods; i++) {
            LocalDate dueDate = calculateDueDate(currentDate, intervalUnit, 1, interval, intervalUnit);
            dueDates.add(dueDate);
            long days = ChronoUnit.DAYS.between(currentDate, dueDate);
            periodDays.add(days);
            effectiveDays.add(days);
            currentDate = dueDate;
        }

        // Handle moratorium (included in loan)
        long moratoriumDays = 0;
        boolean hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq()) &&
                loanDetails.getMoratoriumValue() != null &&
                loanDetails.getMoratoriumPeriod() != null;

        if (hasMoratorium) {
            String moratoriumUnit = loanDetails.getMoratoriumPeriod().toUpperCase();
            int moratoriumValue = loanDetails.getMoratoriumValue();

            moratoriumDays = switch (moratoriumUnit) {
                case "DAYS" -> moratoriumValue;
                case "WEEKS" -> (long) moratoriumValue * CommonUtil.DAYS_IN_WEEK;
                case "MONTHS" -> ChronoUnit.DAYS.between(startDate, startDate.plusMonths(moratoriumValue));
                case "YEARS" -> ChronoUnit.DAYS.between(startDate, startDate.plusYears(moratoriumValue));
                default -> throw new IllegalArgumentException("Invalid moratorium unit: " + moratoriumUnit);
            };
        }

        boolean moratoriumIncluded = hasMoratorium &&
                MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());

        long remainingMoratoriumDays = moratoriumIncluded ? moratoriumDays : 0;
        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));
        if (remainingMoratoriumDays > 0) {
            for (int i = 0; i < totalPeriods && remainingMoratoriumDays > 0; i++) {
                if (remainingMoratoriumDays >= periodDays.get(i)) {
                    skipPeriod.set(i, true);
                    effectiveDays.set(i, 0L);
                    remainingMoratoriumDays -= periodDays.get(i);
                } else {
                    effectiveDays.set(i, periodDays.get(i) - remainingMoratoriumDays);
                    remainingMoratoriumDays = 0;
                }
            }
        }

        // Calculate principal per period based on non-skipped periods
        long totalEffectiveDays = effectiveDays.stream().mapToLong(Long::longValue).sum();
        BigDecimal outstandingPrincipal = loanPrincipal;

        int effectivePeriods = (int) effectiveDays.stream().filter(d -> d > 0).count();
        BigDecimal principalPerPeriod = effectivePeriods > 0
                ? loanPrincipal.divide(BigDecimal.valueOf(effectivePeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN)
                : BigDecimal.ZERO;

        for (int i = 0; i < totalPeriods; i++) {
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i));

            if (skipPeriod.get(i)) {
                dto.setPrincipal(BigDecimal.ZERO);
                dto.setInterest(BigDecimal.ZERO);
                dto.setTotalAmount(BigDecimal.ZERO);
            } else {
                long days = effectiveDays.get(i);

                // Interest on reducing balance
                BigDecimal interestForPeriod = dailyRate
                        .multiply(outstandingPrincipal)
                        .multiply(BigDecimal.valueOf(days))
                        .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

                dto.setPrincipal(principalPerPeriod.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
                dto.setInterest(interestForPeriod);
                dto.setTotalAmount(dto.getPrincipal().add(dto.getInterest()));

                outstandingPrincipal = outstandingPrincipal.subtract(principalPerPeriod);
            }

            dto.setOutstandingInterestBalance(outstandingPrincipal.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
            schedule.add(dto);
        }

        return schedule;
    }


    private int getComputeDays(ProductResponseDto product) {
        PricingConfiguration pricingConfiguration = product.getResponseData().getPricingConfiguration();
        String raw = pricingConfiguration.getIntComputeDays();
        if (raw == null || raw.isEmpty()) {
            throw new BadRequestException(String.format("Invalid pricing configuration  %s for product %s ", raw , product.getResponseData().getId()));
        }
        switch (raw) {

            case "Actual/360":
                return 360;
            case "Actual/365":
                return 365;

            case "Actual/Actual":
            case "30E/360":
                return Year.now().length();
            default:
                // Fallback: split denominator like "30E/360" handles as int
                String[] parts = raw.split("/");
                if (parts.length == 2) {
                    try {
                        return Integer.parseInt(parts[1]);
                    } catch (NumberFormatException e) {
                        log.error("Error processing pricing configuration for product " + product.getResponseData().getId());
                    }
                }
                throw new BadRequestException(String.format("Invalid pricing configuration  %s for product %s ", raw , product.getResponseData().getId()));
        }
    }


    private List<LoanRepaymentScheduleDto> processBulletRePayment(LoanModel loanDetails, LocalDate startDate, BigDecimal loanPrincipal) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();

        ProductResponseDto product = getProduct(loanDetails);
        int years  = getComputeDays(product);
        BigDecimal ratePerAnnum = loanDetails.getInterestRate()
                .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        BigDecimal dailyRate = ratePerAnnum
                .divide(BigDecimal.valueOf(years), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int totalPeriods = calculateTotalRepaymentPeriods(
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(),years
        );

        List<LocalDate> dueDates = new ArrayList<>();
        List<Long> periodDays = new ArrayList<>();
        List<Long> effectiveDays = new ArrayList<>();
        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));

        for (int i = 0; i < totalPeriods; i++) {
            LocalDate next = calculateDueDate(
                    startDate,
                    loanDetails.getRepaymentFrequency().name(),
                    1,
                    "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                            ? loanDetails.getCustomTenor()
                            : 1,
                    "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                            ? loanDetails.getCustomTenorDuration().name()
                            : loanDetails.getRepaymentFrequency().name()
            );
            dueDates.add(next);

            long days = ChronoUnit.DAYS.between(startDate, next);
            periodDays.add(days);
            effectiveDays.add(days);

            startDate = next;
        }

        long remainingMorDays = 0L;
        for (int i = 0; i < totalPeriods && remainingMorDays > 0; i++) {
            if (remainingMorDays >= periodDays.get(i)) {
                skipPeriod.set(i, true);
                effectiveDays.set(i, 0L);
                remainingMorDays -= periodDays.get(i);
            } else {
                effectiveDays.set(i, periodDays.get(i) - remainingMorDays);
                remainingMorDays = 0;
            }
        }

        long totalLoanDays = periodDays.stream().mapToLong(Long::longValue).sum();
        BigDecimal totalInterest = loanPrincipal
                .multiply(dailyRate)
                .multiply(BigDecimal.valueOf(totalLoanDays))
                .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        long totalEffDays = effectiveDays.stream().mapToLong(Long::longValue).sum();
        int effPeriods = (int) effectiveDays.stream().filter(d -> d > 0).count();
        BigDecimal principalPerPeriod = effPeriods > 0
                ? loanPrincipal.divide(BigDecimal.valueOf(effPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN)
                : BigDecimal.ZERO;

        BigDecimal outstandingPrincipal = loanPrincipal;
        BulletType bulletType = loanDetails.getBulletType();
        int lastIdx = totalPeriods - 1;

        for (int i = 0; i < totalPeriods; i++) {
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i));

            if (skipPeriod.get(i)) {
                dto.setPrincipal(BigDecimal.ZERO);
                dto.setInterest(BigDecimal.ZERO);
                dto.setTotalAmount(BigDecimal.ZERO);

            } else {
                long days = effectiveDays.get(i);

                switch (bulletType) {
                    case PRINCIPAL_REPAYMENT -> {
                        if (i < lastIdx) {
                            dto.setPrincipal(principalPerPeriod.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
                            dto.setInterest(BigDecimal.ZERO);
                            dto.setTotalAmount(principalPerPeriod.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
                            outstandingPrincipal = outstandingPrincipal.subtract(principalPerPeriod);
                        } else {
                            dto.setPrincipal(principalPerPeriod.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
                            dto.setInterest(totalInterest);
                            dto.setTotalAmount(principalPerPeriod.add(totalInterest));
                            outstandingPrincipal = BigDecimal.ZERO;
                        }
                    }
                    case INTEREST_REPAYMENT -> {
                        BigDecimal interestForPeriod = dailyRate
                                .multiply(outstandingPrincipal)
                                .multiply(BigDecimal.valueOf(days))
                                .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                        dto.setInterest(interestForPeriod);

                        if (i == lastIdx) {
                            dto.setPrincipal(loanPrincipal);
                            dto.setTotalAmount(loanPrincipal.add(interestForPeriod));
                            outstandingPrincipal = BigDecimal.ZERO;
                        } else {
                            dto.setPrincipal(BigDecimal.ZERO);
                            dto.setTotalAmount(interestForPeriod);
                        }


                    }

                    case NO_REPAYMENT -> {
                        // nothing until last period
                        if (i < lastIdx) {
                            dto.setPrincipal(BigDecimal.ZERO);
                            dto.setInterest(BigDecimal.ZERO);
                            dto.setTotalAmount(BigDecimal.ZERO);
                        } else {
                            dto.setPrincipal(loanPrincipal);
                            dto.setInterest(totalInterest);
                            dto.setTotalAmount(loanPrincipal.add(totalInterest));
                            outstandingPrincipal = BigDecimal.ZERO;
                        }
                    }

                    default -> throw new IllegalArgumentException("Unsupported bullet type: " + bulletType);
                }
            }

            dto.setOutstandingInterestBalance(outstandingPrincipal.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
            schedule.add(dto);
        }

        return schedule;
    }


    private void updateLoanRepaymentSchedule(UUID loanId, List<LoanRepaymentScheduleDto> loanRepaymentSchedule,
                                             LoanModel loanDetails, LocalDate startDate, boolean moveAccrualsToNewSchedule) {

        // get all accured interest
        if (moveAccrualsToNewSchedule) {
            BigDecimal totalInterestOnLoan = this.loanRepaymentScheduleRepository.getAccruedInterestSum(loanId);
            loanRepaymentSchedule.get(0).setAccuredInterest(totalInterestOnLoan);
        } else {
            loanRepaymentSchedule.get(0).setAccuredInterest(BigDecimal.ZERO);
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


    private LoanRepaymentScheduleDto createScheduleDto(LoanModel loanDetails, LocalDate dueDate) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        LoanRepaymentScheduleDto dto = new LoanRepaymentScheduleDto();

        dto.setId(UUID.randomUUID());
        dto.setLoanId(loanDetails.getLoanId());
        dto.setCreatedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        dto.setCreatedById(userProfile.getId());
        dto.setDateCreated(LocalDateTime.now());
        dto.setLastModifiedBy(userProfile.getEmail());
        dto.setScheduleStartDate(dueDate);
        dto.setTenantId(userProfile.getTenant_id());
        dto.setCurrency(loanDetails.getCurrency());
        dto.setDueDate(dueDate);
        dto.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);

        // Initialize balances
        dto.setOutstandingInterestBalance(BigDecimal.ZERO);
        dto.setOutstandingFeesBalance(BigDecimal.ZERO);
        dto.setOutstandingPenaltyBalance(BigDecimal.ZERO);
        dto.setTotalOutstandingBalance(BigDecimal.ZERO);

        return dto;
    }


//    private LocalDate calculateDueDate(LocalDate baseDate, int interval, String unit) {
//        return switch (unit.toUpperCase()) {
//            case "DAYS" -> baseDate.plusDays(interval);
//            case "WEEKS" -> baseDate.plusWeeks(interval);
//            case "MONTHLY" -> baseDate.plusMonths(interval);
//            case "YEARLY" -> baseDate.plusYears(interval);
//            default -> throw new IllegalArgumentException("Unsupported interval unit: " + unit);
//        };
//    }

    // Unified due date calculation
    private LocalDate calculateDueDate(LocalDate start, String frequency, int installment, int interval, String intervalUnit) {
        if ("CUSTOM".equals(frequency)) {
            return calculateCustomDueDate(start, interval * installment, intervalUnit);
        }

        return switch (frequency.toUpperCase()) {
            case "DAILY" -> start.plusDays(installment);
            case "WEEKLY" -> start.plusWeeks(installment);
            case "MONTHLY" -> start.plusMonths(installment);
            case "QUARTERLY" -> start.plusMonths(installment * 3L);
            case "BI_ANNUALLY" -> start.plusMonths(installment * 6L);
            case "YEARLY" -> start.plusYears(installment);
            default -> throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
        };
    }

    private LocalDate calculateCustomDueDate(LocalDate start, int multiplier, String period) {
        return switch (period.toUpperCase()) {
            case "DAYS" -> start.plusDays(multiplier);
            case "WEEKS" -> start.plusWeeks(multiplier);
            case "MONTHS" -> start.plusMonths(multiplier);
            case "QUARTERLY" -> start.plusMonths(multiplier * 3L);
            case "YEARS" -> start.plusYears(multiplier);
            default -> throw new IllegalArgumentException("Invalid custom frequency period: " + period);
        };
    }

//    // Unified due date calculation
//    private LocalDate calculateDueDate(LocalDate start, String frequency, int installment, int interval, String intervalUnit) {
//        if ("CUSTOM".equals(frequency)) {
//            return calculateCustomDueDate(start, interval * installment, intervalUnit);
//        }
//
//        return switch (frequency.toUpperCase()) {
//            case "DAILY" -> start.plusDays(installment);
//            case "WEEKLY" -> start.plusWeeks(installment);
//            case "MONTHLY" -> start.plusMonths(installment);
//            case "QUARTERLY" -> start.plusMonths(installment * 3L);
//            case "BI_ANNUALLY" -> start.plusMonths(installment * 6L);
//            case "YEARLY" -> start.plusYears(installment);
//            default -> throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
//        };
//    }
//
// Custom due date calculation
//    private LocalDate calculateCustomDueDate(LocalDate start, int multiplier, String period) {
//        return switch (period.toUpperCase()) {
//            case "DAYS" -> start.plusDays(multiplier);
//            case "WEEKS" -> start.plusWeeks(multiplier);
//            case "MONTHS" -> start.plusMonths(multiplier);
//            case "QUARTERLY" -> start.plusMonths(multiplier * 3L);
//            case "YEARS" -> start.plusYears(multiplier);
//            default -> throw new IllegalArgumentException("Invalid custom frequency period: " + period);
//        };
//    }

    private int calculateTotalRepaymentPeriods(int tenor, String tenorUnit, String frequency, int years) {
        return switch (tenorUnit.toUpperCase()) {
            case "DAYS" -> (tenor * getPeriodsPerYear(frequency, years)) / years;
            case "WEEKS" -> (tenor * getPeriodsPerYear(frequency, years)) / 52;
            case "MONTHS" -> (tenor * getPeriodsPerYear(frequency, years)) / 12;
            case "YEARS" -> tenor * getPeriodsPerYear(frequency, years);
            default -> throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit);
        };
    }

    private int getPeriodsPerYear(String frequency, int years) {
        return switch (frequency.toUpperCase()) {
            case "DAILY" -> years;
            case "WEEKLY" -> 52;
            case "MONTHLY" -> 12;
            case "QUARTERLY" -> 4;
            case "BI_ANNUALLY" -> 2;
            case "YEARLY" -> 1;
            default -> throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
        };
    }

    private ProductResponseDto getProduct(LoanModel loanDetails) {
        try {
            ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanDetails.getProductId());
            return productResponseDto;
        } catch (Exception e) {
            throw new BadRequestException("Error retrieving product details for Product ID: "
                    + loanDetails.getProductId());
        }
    }
}
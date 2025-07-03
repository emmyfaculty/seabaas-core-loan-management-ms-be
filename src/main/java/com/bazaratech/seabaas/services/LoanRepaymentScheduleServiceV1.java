package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodClient;
import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodRequestDto;
import com.bazaratech.seabaas.client.fiscalperiod.FiscalPeriodResponseDto;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.LoanTermsDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.RepaymentScheduleRequestDto;
import com.bazaratech.seabaas.enums.BulletType;
import com.bazaratech.seabaas.enums.DayCountConvention;
import com.bazaratech.seabaas.enums.InterestValueEffectiveDateEnum;
import com.bazaratech.seabaas.enums.LoanCustomTenorPeriod;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.enums.MoratoriumTypeEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.lms.LoanModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.lms.LoanRequestModel;
import com.bazaratech.seabaas.model.lms.LoanTranchModel;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.LoanRequestRepository;
import com.bazaratech.seabaas.repository.lms.LoanTranchRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.LoggerUtil;
import com.bazaratech.seabaas.util.SpringContext;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static com.bazaratech.seabaas.enums.LoanRepaymentFrequency.ANNUALLY;
import static com.bazaratech.seabaas.enums.LoanRepaymentFrequency.BI_ANNUALLY;
import static com.bazaratech.seabaas.enums.LoanRepaymentFrequency.CUSTOM;
import static com.bazaratech.seabaas.enums.LoanRepaymentFrequency.DAILY;
import static com.bazaratech.seabaas.enums.LoanRepaymentFrequency.MONTHLY;
import static com.bazaratech.seabaas.enums.LoanRepaymentFrequency.QUARTERLY;
import static com.bazaratech.seabaas.enums.LoanRepaymentFrequency.WEEKLY;
import static com.bazaratech.seabaas.util.CommonUtil.DAYS_IN_MONTH;
import static com.bazaratech.seabaas.util.CommonUtil.DAYS_IN_WEEK;
import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;


@Service
public class LoanRepaymentScheduleServiceV1 {
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final LoanTranchRepository loanTranchRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final CommonUtil commonUtil;
    private final ModelMapper modelMapper;
    private final FiscalPeriodClient fiscalPeriodClient;

    @Value("${isFiscalPeriodEnabled}")
    private boolean isFiscalPeriodEnabled;

    Map<String, String> changedFields = new HashMap<>();
    @Autowired
    private LoggerUtil log;

    @Autowired
    public LoanRepaymentScheduleServiceV1(LoanRepository loanRepository,
                                          RetrieveProductCreditFactoryDetails productDetails,
                                          LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil,
                                          AuditLogPublisherService auditLogPublisherService, LoanRequestRepository loanRequestRepository,
                                          LoanTranchRepository loanTranchRepository, LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, CommonUtil commonUtil, ModelMapper modelMapper, FiscalPeriodClient fiscalPeriodClient) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.loanRequestRepository = loanRequestRepository;
        this.productDetails = productDetails;
        this.loanTranchRepository = loanTranchRepository;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.commonUtil = commonUtil;
        this.modelMapper = modelMapper;
        this.fiscalPeriodClient = fiscalPeriodClient;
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


        validateLoanDetails(loanDetails);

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

        ProductResponseDto product = getProduct(loanDetails);

        if(isLoanModification) {
            Map<String, Integer> tenorMap = convertToTenorMap(0l, product);
        }

        if (loanDetails.isTranchedDisbursementEnabled()) {
            loanPrincipal = totalDisbursedAmount;
        }

        if (loanDetails.getInterestValueScheduledDate() != null && loanDetails.getInterestValueEffectiveDate()
                .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
            startDate = LocalDate.from(loanDetails.getInterestValueScheduledDate().toLocalDateTime());
        }

        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();


        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {
            schedule = processFixedPayment(loanDetails, startDate, loanPrincipal, product);
        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {
            schedule = processReducingBalance(loanDetails, startDate, loanPrincipal, product);
        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {
            schedule = processBulletRePayment(loanDetails, startDate, loanPrincipal, product);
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

        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,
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


    private List<LoanRepaymentScheduleDto> processFixedPayment(LoanModel loanDetails, LocalDate startDate, BigDecimal loanPrincipal, ProductResponseDto product) {


        int gracePeriod = getGracePeriodInDays(product);
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear  = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name()) ? loanDetails.getCustomTenor() : 1;
        BigDecimal dailyRate = calculateDailyRate(loanDetails.getInterestRate(), daysInYear);
        long moratoriumDays = 0;
        boolean hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq()) &&
                loanDetails.getMoratoriumValue() != null &&
                loanDetails.getMoratoriumPeriod() != null;


        if (hasMoratorium) {
            String moratoriumUnit = loanDetails.getMoratoriumPeriod().toUpperCase();
            int moratoriumValue = loanDetails.getMoratoriumValue();
            moratoriumDays = getMoratoriumUnit(moratoriumUnit, moratoriumValue, startDate, daysInYear);
        }

        boolean moratoriumIncluded = hasMoratorium &&
                loanDetails.getMoratoriumDuration() != null &&
                MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());

//        int totalPeriods = calculateTotalRepaymentPeriods(loanDetails.getTenorValue(), loanDetails.getTenorPeriod().name(),
//                loanDetails.getRepaymentFrequency().name(), daysInYear,
//                loanDetails.getCustomTenorDuration());

        LocalDate endDate = calculateLoanEndDate(
                startDate,
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name()
        );

        int totalPeriods = calculateTotalRepaymentPeriods(
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(),
                startDate,
                endDate,
                loanDetails.getCustomTenorDuration()
        );

        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();

        if (hasMoratorium && !moratoriumIncluded) {
            String moratoriumUnit = loanDetails.getMoratoriumPeriod().toUpperCase();
            int moratoriumValue = loanDetails.getMoratoriumValue();
            LocalDate moratoriumDate = startDate;

            for (int i = 0; i < moratoriumValue; i++) {
                moratoriumDate = switch (moratoriumUnit) {
                    case "DAYS" -> moratoriumDate.plusDays(1);
                    case "WEEKS" -> moratoriumDate.plusWeeks(1);
                    case "MONTHS" -> moratoriumDate.plusMonths(1);
                    case "YEARS" -> moratoriumDate.plusYears(1);
                    default -> throw new IllegalArgumentException("Invalid moratorium unit: " + moratoriumUnit);
                };

                LoanRepaymentScheduleDto moratoriumDto = createScheduleDto(loanDetails, moratoriumDate, gracePeriod);
                moratoriumDto.setPrincipal(BigDecimal.ZERO);
                moratoriumDto.setInterest(BigDecimal.ZERO);
                moratoriumDto.setTotalAmount(BigDecimal.ZERO);
                schedule.add(moratoriumDto);
            }

            startDate = moratoriumDate;
        }
        // Calculate total loan duration in days
        long totalLoanDays  =  computeTotalLoanDays(startDate, loanDetails.getTenorValue(), loanDetails.getTenorPeriod().name().toUpperCase());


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

        int fixedDueDay = startDate.getDayOfMonth();

        for (int i = 0; i < totalPeriods; i++) {
            LocalDate dueDate;
            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
                // For Actual/360 monthly: Add interval months then adjust to fixed day
//                dueDate = currentDate.plusDays(interval);
                dueDate = calculateDueDate(
                        currentDate,
                        loanDetails.getRepaymentFrequency().name(),
                        1,  // Installment increment
                        interval,
                        loanDetails.getTenorPeriod().name(),
                        isActual360
                );
                dueDate = adjustToSameDay(dueDate, fixedDueDay);
            } else {
                dueDate = calculateDueDate(
                        currentDate,
                        loanDetails.getRepaymentFrequency().name(),
                        1,  // Installment increment
                        interval,
                        loanDetails.getTenorPeriod().name(),
                        isActual360
                );
            }
            dueDates.add(dueDate);
            long daysBetween =  ChronoUnit.DAYS.between(currentDate, dueDate);
//            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
//                daysBetween  = DAYS_IN_MONTH;
//            }
            periodDays.add(daysBetween);
            effectiveDays.add(daysBetween);
            currentDate = dueDate;
        }

        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));

        if (hasMoratorium && moratoriumIncluded) {
            int periodsToSkip = 0;
            switch (loanDetails.getMoratoriumPeriod().toUpperCase()) {
                case "DAYS" -> {
                    long remainingDays = moratoriumDays;
                    for (int i = 0; i < totalPeriods && remainingDays > 0; i++) {
                        if (remainingDays >= periodDays.get(i)) {
                            skipPeriod.set(i, true);
                            effectiveDays.set(i, 0L);
                            remainingDays -= periodDays.get(i);
                        } else {
                            // Partial moratorium on this period
                            effectiveDays.set(i, periodDays.get(i) - remainingDays);
                            remainingDays = 0;
                        }
                    }
                }
                case "WEEKS", "MONTHS", "YEARS" -> {
                    // Treat each moratorium value as a full period to skip
                    periodsToSkip = loanDetails.getMoratoriumValue();
                    for (int i = 0; i < periodsToSkip && i < totalPeriods; i++) {
                        skipPeriod.set(i, true);
                        effectiveDays.set(i, 0L);
                    }
                }
                default -> throw new IllegalArgumentException("Unsupported moratorium unit: " + loanDetails.getMoratoriumPeriod());
            }
        }

        long totalDays;
        if(isFiscalPeriodEnabled) {
            FiscalPeriodResponseDto.FiscalPeriodResponseData fiscalPeriodByDateCount = fiscalPeriodByDateCount(loanDetails, startDate, totalLoanDays);
            assert fiscalPeriodByDateCount != null;
            totalDays = fiscalPeriodByDateCount.getTotal_days();
        }else {
            totalDays = periodDays.stream().mapToLong(Long::longValue).sum();
        }
        long totalEffectiveDays = effectiveDays.stream().mapToLong(Long::longValue).sum();

        // Calculate interest based on effective loan days
        BigDecimal totalInterest = loanPrincipal.multiply(dailyRate).multiply(BigDecimal.valueOf(totalDays)).setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        BigDecimal outstandingPrincipal = loanPrincipal;

        for (int i = 0; i < totalPeriods; i++) {
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), gracePeriod);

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
                dto.setPrincipal(roundBigDecimalAmount(principalForPeriod));
                dto.setInterest(roundBigDecimalAmount(interestForPeriod));
                dto.setTotalAmount(roundBigDecimalAmount(principalForPeriod.add(interestForPeriod)));
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                outstandingPrincipal = outstandingPrincipal.subtract(principalForPeriod);
            }
            dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
            dto.setScheduleStartDate(startDate);
            if(i > 0) {
                dto.setScheduleStartDate(dto.getDueDate());
            }
            schedule.add(dto);
        }
        return schedule;
    }



    public List<LoanRepaymentScheduleDto> processReducingBalance(
            LoanModel loanDetails,
            LocalDate startDate,
            BigDecimal loanPrincipal,
            ProductResponseDto product
    ) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();

        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = DayCountConvention.ACTUAL_360.name().equals(interestComputeType);
        BigDecimal ratePerAnnum = loanDetails.getInterestRate()
                .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getCustomTenor()
                : 1;

        LocalDate endDate = calculateLoanEndDate(
                startDate,
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name()
        );
        int originalTotalPeriods = calculateTotalRepaymentPeriods(
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(),
                startDate,
                endDate,
                loanDetails.getCustomTenorDuration()
        );

        boolean hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
                && loanDetails.getMoratoriumValue() != null
                && loanDetails.getMoratoriumPeriod() != null;
        int moratoriumPeriods = hasMoratorium
                ? loanDetails.getMoratoriumValue()
                : 0;

        // Validate moratorium period compatibility with repayment frequency
        if (hasMoratorium) {
            validateMoratoriumPeriod(loanDetails);
        }

        int totalPeriods;
        int repaymentPeriods;
        if (hasMoratorium && MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration())) {
            totalPeriods = originalTotalPeriods;
            repaymentPeriods = originalTotalPeriods - moratoriumPeriods;
        } else {
            totalPeriods = originalTotalPeriods + moratoriumPeriods;
            repaymentPeriods = originalTotalPeriods;
        }
        if (repaymentPeriods <= 0) {
            throw new IllegalArgumentException("Moratorium periods cannot exceed or equal total periods.");
        }

        // Generate due dates
        List<LocalDate> dueDates = new ArrayList<>();
        LocalDate currentDate = startDate;
        int fixedDueDay = startDate.getDayOfMonth();
        for (int i = 0; i < totalPeriods; i++) {
            LocalDate dueDate = calculateDueDate(
                    currentDate,
                    loanDetails.getRepaymentFrequency().name(),
                    1,
                    interval,
                    loanDetails.getTenorPeriod().name(),
                    isActual360
            );
            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
                dueDate = adjustToSameDay(dueDate, fixedDueDay);
            }
            dueDates.add(dueDate);
            currentDate = dueDate;
        }

        // Set up moratorium periods
        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));
        for (int i = 0; i < moratoriumPeriods; i++) {
            skipPeriod.set(i, true);
        }

        // Calculate periodic interest rate
        int frequencyPerYear = switch (loanDetails.getRepaymentFrequency()) {
            case DAILY -> daysInYear;
            case WEEKLY -> 52;
            case MONTHLY -> 12;
            case QUARTERLY -> 4;
            case BI_ANNUALLY -> 2;
            case ANNUALLY -> 1;
            case CUSTOM -> throw new IllegalArgumentException("CUSTOM frequency requires special handling");
            default -> throw new IllegalArgumentException("Unsupported frequency: " + loanDetails.getRepaymentFrequency());
        };
        BigDecimal ratePerPeriod = ratePerAnnum
                .divide(BigDecimal.valueOf(frequencyPerYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        // Calculate adjusted principal for EMI calculation when moratorium is included in tenor
        BigDecimal adjustedPrincipal = loanPrincipal;
        if (hasMoratorium && MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration())) {
            // Calculate interest that accrues during moratorium periods
            BigDecimal moratoriumInterest = loanPrincipal
                    .multiply(ratePerPeriod)
                    .multiply(BigDecimal.valueOf(moratoriumPeriods))
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            adjustedPrincipal = loanPrincipal.add(moratoriumInterest);
        }

        // Calculate EMI for reducing balance method using adjusted principal
        BigDecimal emi = BigDecimal.ZERO;
        if (ratePerPeriod.compareTo(BigDecimal.ZERO) > 0 && repaymentPeriods > 0) {
            // Standard EMI calculation: P * r * (1+r)^n / ((1+r)^n - 1)
            BigDecimal onePlusRate = BigDecimal.ONE.add(ratePerPeriod);
            BigDecimal onePlusRatePowerN = onePlusRate.pow(repaymentPeriods);
            emi = adjustedPrincipal
                    .multiply(ratePerPeriod)
                    .multiply(onePlusRatePowerN)
                    .divide(onePlusRatePowerN.subtract(BigDecimal.ONE), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        } else if (ratePerPeriod.compareTo(BigDecimal.ZERO) == 0 && repaymentPeriods > 0) {
            emi = adjustedPrincipal.divide(BigDecimal.valueOf(repaymentPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        }

        // Build schedule entries
        BigDecimal outstandingPrincipal = loanPrincipal;
        int gracePeriod = getGracePeriodInDays(product);

        for (int i = 0; i < totalPeriods; i++) {
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), gracePeriod);
            dto.setScheduleStartDate(i == 0 ? startDate : dueDates.get(i - 1));

            if (skipPeriod.get(i)) {
                // Moratorium period: handle based on whether moratorium is included in tenor
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                dto.setPrincipal(BigDecimal.ZERO);
                dto.setTotalAmount(BigDecimal.ZERO);

                if (hasMoratorium && MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration())) {
                    // Included in tenor: calculate and capitalize interest, no payment required
                    BigDecimal interest = outstandingPrincipal.multiply(ratePerPeriod)
                            .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                    dto.setInterest(roundBigDecimalAmount(interest));

                    // Capitalize interest - add to outstanding balance
                    outstandingPrincipal = outstandingPrincipal.add(interest);
                    dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                } else {
                    // Not included in tenor: no payments, outstanding balance remains same
                    dto.setInterest(BigDecimal.ZERO);
                    // Outstanding balance remains unchanged during moratorium
                    dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                }
            } else {
                // Regular repayment period
                BigDecimal interestForPeriod = outstandingPrincipal.multiply(ratePerPeriod)
                        .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                BigDecimal principalForPeriod = emi.subtract(interestForPeriod);

                // Ensure principal payment doesn't exceed outstanding balance
                if (principalForPeriod.compareTo(outstandingPrincipal) > 0) {
                    principalForPeriod = outstandingPrincipal;
                }

                // Handle final payment adjustment to clear any remaining balance
                if (i == totalPeriods - 1 || principalForPeriod.compareTo(outstandingPrincipal) >= 0) {
                    principalForPeriod = outstandingPrincipal;
                    // Recalculate interest for the actual outstanding amount
                    interestForPeriod = outstandingPrincipal.multiply(ratePerPeriod)
                            .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                }

                BigDecimal totalPayment = principalForPeriod.add(interestForPeriod);

                dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                dto.setInterest(roundBigDecimalAmount(interestForPeriod));
                dto.setPrincipal(roundBigDecimalAmount(principalForPeriod));
                dto.setTotalAmount(roundBigDecimalAmount(totalPayment));

                outstandingPrincipal = outstandingPrincipal.subtract(principalForPeriod);

                // Ensure outstanding balance doesn't go negative due to rounding
                if (outstandingPrincipal.compareTo(BigDecimal.ZERO) < 0) {
                    outstandingPrincipal = BigDecimal.ZERO;
                }

                dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
            }

            schedule.add(dto);
        }

        return schedule;
    }

    /**
     * Validates that moratorium period is compatible with repayment frequency.
     * Moratorium period must be greater than or equal to repayment frequency period.
     *
     * @param loanDetails The loan details containing moratorium and repayment frequency information
     * @throws IllegalArgumentException if moratorium period is invalid
     */
    private void validateMoratoriumPeriod(LoanModel loanDetails) {
        if (!Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq()) ||
                loanDetails.getMoratoriumValue() == null ||
                loanDetails.getMoratoriumValue() == 0) {
            return; // No validation needed for zero or null moratorium
        }

        int moratoriumDays = convertPeriodToDays(
                loanDetails.getMoratoriumValue(),
                loanDetails.getMoratoriumPeriod()
        );

        int repaymentFreqDays = convertRepaymentFrequencyToDays(
                loanDetails.getRepaymentFrequency()
        );

        if (moratoriumDays < repaymentFreqDays) {
            String suggestion = generateValidationSuggestion(
                    loanDetails.getMoratoriumValue(),
                    loanDetails.getMoratoriumPeriod(),
                    loanDetails.getRepaymentFrequency(),
                    repaymentFreqDays
            );

            throw new IllegalArgumentException(
                    String.format(
                            "Invalid moratorium: %d %s (%d days) is less than repayment frequency %s (%d days). %s",
                            loanDetails.getMoratoriumValue(),
                            loanDetails.getMoratoriumPeriod().toLowerCase(),
                            moratoriumDays,
                            loanDetails.getRepaymentFrequency().name().toLowerCase(),
                            repaymentFreqDays,
                            suggestion
                    )
            );
        }
    }

    /**
     * Converts a period value and type to equivalent days.
     *
     * @param value The period value (e.g., 2 for "2 weeks")
     * @param period The period type (DAILY, WEEKLY, MONTHLY, etc.)
     * @return The equivalent number of days
     */
    private int convertPeriodToDays(int value, String period) {
        return switch (period) {
            case "DAYS" -> value * 1;
            case "WEEKS" -> value * 7;
            case "MONTHS" -> value * 30;
            case "YEARS" -> value * 360;
            default -> throw new IllegalArgumentException("Unsupported period type: " + period);
        };


    }

    /**
     * Converts repayment frequency to equivalent days.
     *
     * @param frequency The repayment frequency
     * @return The equivalent number of days for one repayment period
     */
    private int convertRepaymentFrequencyToDays(LoanRepaymentFrequency frequency) {
        return switch (frequency) {
            case DAILY -> 1;
            case WEEKLY -> 7;
            case MONTHLY -> 30;
            case QUARTERLY -> 90;
            case BI_ANNUALLY -> 180;
            case ANNUALLY -> 360;
            case CUSTOM -> throw new IllegalArgumentException("CUSTOM frequency requires special handling for validation");
            default -> throw new IllegalArgumentException("Unsupported repayment frequency: " + frequency);
        };
    }

    /**
     * Generates helpful suggestion for valid moratorium periods.
     *
     * @param moratoriumValue The current moratorium value
     * @param moratoriumPeriod The current moratorium period type
     * @param repaymentFrequency The repayment frequency
     * @param repaymentFreqDays The repayment frequency in days
     * @return A helpful suggestion message
     */
    private String generateValidationSuggestion(
            int moratoriumValue,
            String moratoriumPeriod,
            LoanRepaymentFrequency repaymentFrequency,
            int repaymentFreqDays) {

        return switch (moratoriumPeriod) {
            case "DAYS" -> String.format("Minimum required: %d days.", repaymentFreqDays);
            case "WEEKS" -> {
                int minWeeks = (int) Math.ceil((double) repaymentFreqDays / 7);
                yield String.format("Minimum required: %d weeks.", minWeeks);
            }
            case "MONTHS" -> {
                int minMonths = (int) Math.ceil((double) repaymentFreqDays / 30);
                yield String.format("Minimum required: %d months.", minMonths);
            }
            case "YEARS" -> {
                int minYears = (int) Math.ceil((double) repaymentFreqDays / 360);
                yield String.format("Minimum required: %d years.", minYears);
            }
            default -> "Please use a valid moratorium period.";
        };
    }

//    private List<LoanRepaymentScheduleDto> processReducingBalance(
//            LoanModel loanDetails,
//            LocalDate startDate,
//            BigDecimal loanPrincipal,
//            ProductResponseDto product
//    ) {
//        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();
//
//        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
//        int gracePeriod = getGracePeriodInDays(product);
//        int daysInYear = (int) computeDays.get("year");
//        String interestComputeType = (String) computeDays.get("computeType");
//        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());
//
//        BigDecimal ratePerAnnum = loanDetails.getInterestRate()
//                .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
//                ? loanDetails.getCustomTenor()
//                : 1;
//
//        LocalDate endDate = calculateLoanEndDate(
//                startDate,
//                loanDetails.getTenorValue(),
//                loanDetails.getTenorPeriod().name()
//        );
//
//        int totalPeriods = calculateTotalRepaymentPeriods(
//                loanDetails.getTenorValue(),
//                loanDetails.getTenorPeriod().name(),
//                loanDetails.getRepaymentFrequency().name(),
//                startDate,
//                endDate,
//                loanDetails.getCustomTenorDuration()
//        );
//
//        List<LocalDate> dueDates = new ArrayList<>();
//        LocalDate currentDate = startDate;
//        int fixedDueDay = startDate.getDayOfMonth();
//
//        for (int i = 0; i < totalPeriods; i++) {
//            LocalDate dueDate = calculateDueDate(
//                    currentDate,
//                    loanDetails.getRepaymentFrequency().name(),
//                    1,
//                    interval,
//                    loanDetails.getTenorPeriod().name(),
//                    isActual360
//            );
//
//            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
//                dueDate = adjustToSameDay(dueDate, fixedDueDay);
//            }
//
//            dueDates.add(dueDate);
//            currentDate = dueDate;
//        }
//
//        // Validate and calculate moratorium periods
//        boolean hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
//                && loanDetails.getMoratoriumValue() != null
//                && loanDetails.getMoratoriumPeriod() != null;
//
//        int moratoriumPeriods = 0;
//        if (hasMoratorium &&
//                MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration())) {
//            moratoriumPeriods = loanDetails.getMoratoriumValue();
//        }
//
//        // Mark periods to skip
//        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));
//        for (int i = 0; i < moratoriumPeriods && i < totalPeriods; i++) {
//            skipPeriod.set(i, true);
//        }
//
//        // Determine frequency per year
//        int frequencyPerYear = switch (loanDetails.getRepaymentFrequency()) {
//            case DAILY -> daysInYear;
//            case WEEKLY -> 52;
//            case MONTHLY -> 12;
//            case QUARTERLY -> 4;
//            case BI_ANNUALLY -> 2;
//            case ANNUALLY -> 1;
//            default -> throw new IllegalArgumentException("Unsupported frequency");
//        };
//
//        BigDecimal ratePerPeriod = ratePerAnnum
//                .divide(BigDecimal.valueOf(frequencyPerYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//        // Apply EMI amortization formula
//        BigDecimal onePlusRPowerN = BigDecimal.ONE.add(ratePerPeriod).pow(totalPeriods);
//        BigDecimal emi = loanPrincipal
//                .multiply(ratePerPeriod)
//                .multiply(onePlusRPowerN)
//                .divide(onePlusRPowerN.subtract(BigDecimal.ONE), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//        BigDecimal outstandingPrincipal = loanPrincipal;
//
//        for (int i = 0; i < totalPeriods; i++) {
//            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), gracePeriod);
//            dto.setScheduleStartDate(i == 0 ? startDate : dueDates.get(i - 1));
//
//            if (skipPeriod.get(i)) {
//                dto.setPrincipal(BigDecimal.ZERO);
//                dto.setInterest(BigDecimal.ZERO);
//                dto.setTotalAmount(BigDecimal.ZERO);
//            } else {
//                BigDecimal interestForPeriod = outstandingPrincipal
//                        .multiply(ratePerPeriod)
//                        .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//                BigDecimal principalForPeriod = emi.subtract(interestForPeriod);
//
//                dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
//                dto.setPrincipal(roundBigDecimalAmount(principalForPeriod));
//                dto.setInterest(roundBigDecimalAmount(interestForPeriod));
//                dto.setTotalAmount(roundBigDecimalAmount(emi));
//
//                outstandingPrincipal = outstandingPrincipal.subtract(principalForPeriod);
//            }
//
//            dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
//            schedule.add(dto);
//        }
//
//        return schedule;
//    }


//    private List<LoanRepaymentScheduleDto> processReducingBalance(
//            LoanModel loanDetails,
//            LocalDate startDate,
//            BigDecimal loanPrincipal,
//            ProductResponseDto product
//    ) {
//        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();
//
//        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
//        int gracePeriod = getGracePeriodInDays(product);
//        int daysInYear = (int) computeDays.get("year");
//        String interestComputeType = (String) computeDays.get("computeType");
//        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());
//
//        BigDecimal ratePerAnnum = loanDetails.getInterestRate()
//                .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
//                ? loanDetails.getCustomTenor()
//                : 1;
//
//        LocalDate endDate = calculateLoanEndDate(
//                startDate,
//                loanDetails.getTenorValue(),
//                loanDetails.getTenorPeriod().name()
//        );
//
//        int totalPeriods = calculateTotalRepaymentPeriods(
//                loanDetails.getTenorValue(),
//                loanDetails.getTenorPeriod().name(),
//                loanDetails.getRepaymentFrequency().name(),
//                startDate,
//                endDate,
//                loanDetails.getCustomTenorDuration()
//        );
//
//        List<LocalDate> dueDates = new ArrayList<>();
//        LocalDate currentDate = startDate;
//        int fixedDueDay = startDate.getDayOfMonth();
//
//        for (int i = 0; i < totalPeriods; i++) {
//            LocalDate dueDate = calculateDueDate(
//                    currentDate,
//                    loanDetails.getRepaymentFrequency().name(),
//                    1,
//                    interval,
//                    loanDetails.getTenorPeriod().name(),
//                    isActual360
//            );
//
//            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
//                dueDate = adjustToSameDay(dueDate, fixedDueDay);
//            }
//
//            dueDates.add(dueDate);
//            currentDate = dueDate;
//        }
//
//        // Moratorium logic
//        long moratoriumDays = 0;
//        boolean hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
//                && loanDetails.getMoratoriumValue() != null
//                && loanDetails.getMoratoriumPeriod() != null;
//
//        if (hasMoratorium) {
//            String moratoriumUnit = loanDetails.getMoratoriumPeriod().toUpperCase();
//            int moratoriumValue = loanDetails.getMoratoriumValue();
//            moratoriumDays = getMoratoriumUnit(moratoriumUnit, moratoriumValue, startDate, daysInYear);
//        }
//
//        boolean moratoriumIncluded = hasMoratorium &&
//                MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());
//
//        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));
//
//        long remainingMoratoriumDays = moratoriumIncluded ? moratoriumDays : 0;
//        if (remainingMoratoriumDays > 0) {
//            for (int i = 0; i < totalPeriods && remainingMoratoriumDays > 0; i++) {
//                skipPeriod.set(i, true);
//                remainingMoratoriumDays--; // decrement by 1 period
//            }
//        }
//
//        // Determine frequency per year
//        int frequencyPerYear = switch (loanDetails.getRepaymentFrequency()) {
//            case DAILY -> daysInYear;
//            case MONTHLY -> 12;
//            case QUARTERLY -> 4;
//            case WEEKLY -> 52;
//            case BI_ANNUALLY -> 2;
//            case ANNUALLY -> 1;
//            default -> throw new IllegalArgumentException("Unsupported frequency");
//        };
//
//        BigDecimal ratePerPeriod = ratePerAnnum
//                .divide(BigDecimal.valueOf(frequencyPerYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//        // Apply EMI amortization formula
//        BigDecimal onePlusRPowerN = BigDecimal.ONE.add(ratePerPeriod).pow(totalPeriods);
//        BigDecimal emi = loanPrincipal
//                .multiply(ratePerPeriod)
//                .multiply(onePlusRPowerN)
//                .divide(onePlusRPowerN.subtract(BigDecimal.ONE), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//        BigDecimal outstandingPrincipal = loanPrincipal;
//
//        for (int i = 0; i < totalPeriods; i++) {
//            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), gracePeriod);
//            dto.setScheduleStartDate(i == 0 ? startDate : dueDates.get(i - 1));
//
//            if (skipPeriod.get(i)) {
//                dto.setPrincipal(BigDecimal.ZERO);
//                dto.setInterest(BigDecimal.ZERO);
//                dto.setTotalAmount(BigDecimal.ZERO);
//            } else {
//                BigDecimal interestForPeriod = outstandingPrincipal
//                        .multiply(ratePerPeriod)
//                        .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
//
//                BigDecimal principalForPeriod = emi.subtract(interestForPeriod);
//
//                dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
//                dto.setPrincipal(roundBigDecimalAmount(principalForPeriod));
//                dto.setInterest(roundBigDecimalAmount(interestForPeriod));
//                dto.setTotalAmount(roundBigDecimalAmount(emi));
//
//                outstandingPrincipal = outstandingPrincipal.subtract(principalForPeriod);
//            }
//            dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
//
//            schedule.add(dto);
//        }
//
//        return schedule;
//    }


    private List<LoanRepaymentScheduleDto> processBulletRePayment(
            LoanModel loanDetails,
            LocalDate startDate,
            BigDecimal loanPrincipal,
            ProductResponseDto product
    ) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();
        int gracePeriod = getGracePeriodInDays(product);
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());

        BigDecimal ratePerAnnum = loanDetails.getInterestRate()
                .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getCustomTenor()
                : 1;

        LocalDate maturityDate = switch (loanDetails.getTenorPeriod()) {
            case HOURS -> throw new IllegalArgumentException("HOURS not supported");
            case DAYS -> startDate.plusDays(loanDetails.getTenorValue());
            case WEEKS -> startDate.plusWeeks(loanDetails.getTenorValue());
            case MONTHS -> startDate.plusMonths(loanDetails.getTenorValue());
            case YEARS -> startDate.plusYears(loanDetails.getTenorValue());
        };

        List<LocalDate> dueDates = new ArrayList<>();
        List<Long> effectiveDays = new ArrayList<>();
        LocalDate periodStart = startDate;

        while (!periodStart.isAfter(maturityDate)) {
            LocalDate periodEnd = calculateDueDate(
                    periodStart,
                    loanDetails.getRepaymentFrequency().name(),
                    interval,
                    interval,
                    loanDetails.getTenorPeriod().name(),
                    isActual360
            );

            if (periodEnd.isAfter(maturityDate)) {
                periodEnd = maturityDate;
            }

            dueDates.add(periodEnd);
            long daysBetween =  ChronoUnit.DAYS.between(periodStart, periodEnd);
            effectiveDays.add(daysBetween);
            periodStart = periodEnd;

            if (periodEnd.equals(maturityDate)) break;
        }

        long totalEffectiveDays ;
        long totalLoanDays  =  computeTotalLoanDays(startDate, loanDetails.getTenorValue(), loanDetails.getTenorPeriod().name().toUpperCase());

        if(isFiscalPeriodEnabled) {
            FiscalPeriodResponseDto.FiscalPeriodResponseData fiscalPeriodByDateCount = fiscalPeriodByDateCount(loanDetails, startDate, totalLoanDays);
            assert fiscalPeriodByDateCount != null;
            totalEffectiveDays = fiscalPeriodByDateCount.getTotal_days();
        }else {
            totalEffectiveDays =  effectiveDays.stream().mapToLong(Long::longValue).sum();
        }

        BigDecimal totalInterest = loanPrincipal
                .multiply(ratePerAnnum)
                .multiply(BigDecimal.valueOf(totalEffectiveDays))
                .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int effPeriods = (int) effectiveDays.stream().filter(d -> d > 0).count();
        BigDecimal principalPerPeriod = effPeriods > 0
                ? loanPrincipal.divide(BigDecimal.valueOf(effPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN)
                : BigDecimal.ZERO;

        BigDecimal outstandingPrincipal = loanPrincipal;
        BulletType bulletType = loanDetails.getBulletType();
        int lastIdx = dueDates.size() - 1;

        LocalDate currentStartDate = startDate;
        for (int i = 0; i < dueDates.size(); i++) {
            LocalDate dueDate = dueDates.get(i);
            long days = effectiveDays.get(i);
            BigDecimal periodInterest = loanPrincipal
                    .multiply(ratePerAnnum)
                    .multiply(BigDecimal.valueOf(days))
                    .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDate, gracePeriod);
            dto.setScheduleStartDate(currentStartDate);
            switch (bulletType) {
                case PRINCIPAL_REPAYMENT -> {
                    BigDecimal principal = principalPerPeriod;
                    BigDecimal interest = (i == lastIdx) ? totalInterest : BigDecimal.ZERO;
                    BigDecimal total = principal.add(interest);
                    dto.setPrincipal(roundBigDecimalAmount(principal));
                    dto.setInterest(roundBigDecimalAmount(interest));
                    dto.setTotalAmount(roundBigDecimalAmount(total));
                    dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                    outstandingPrincipal = outstandingPrincipal.subtract(principal);
                    dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                }

                case INTEREST_REPAYMENT -> {
                    BigDecimal principal = (i == lastIdx) ? loanPrincipal : BigDecimal.ZERO;
                    BigDecimal total = periodInterest.add(principal);
                    dto.setInterest(periodInterest);
                    dto.setPrincipal(principal);
                    dto.setTotalAmount(total);
                    dto.setOpeningPrincialBalance(principal);
                    outstandingPrincipal = outstandingPrincipal.subtract(principal);
                    if (i == lastIdx) outstandingPrincipal = BigDecimal.ZERO;
                    dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                }

                case NO_REPAYMENT -> {
                    if (i < lastIdx) {
                        dto.setOpeningPrincialBalance(BigDecimal.ZERO);
                        dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                        dto.setPrincipal(BigDecimal.ZERO);
                        dto.setInterest(BigDecimal.ZERO);
                        dto.setTotalAmount(BigDecimal.ZERO);
                    } else {
                        dto.setPrincipal(roundBigDecimalAmount(loanPrincipal));
                        dto.setInterest(roundBigDecimalAmount(totalInterest));
                        dto.setTotalAmount(roundBigDecimalAmount(loanPrincipal.add(totalInterest)));
                        dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                        outstandingPrincipal = outstandingPrincipal.subtract(principalPerPeriod);
                        if (i == lastIdx) outstandingPrincipal = BigDecimal.ZERO;
                        dto.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                    }
                }

                default -> throw new IllegalArgumentException("Unsupported bullet type: " + bulletType);
            }

            schedule.add(dto);
            currentStartDate = dueDate;
        }

        return schedule;
    }






    private long getMoratoriumUnit(
            String moratoriumUnit,
            int    moratoriumValue,
            LocalDate startDate,
            int daysInYear
    ) {
        switch (moratoriumUnit) {
            case "DAYS":
                return moratoriumValue;
            case "WEEKS":
                return (long) moratoriumValue * DAYS_IN_WEEK;
            case "MONTHS":
//                if (isActual360) {
//                    return (long) moratoriumValue * (daysInYear / 12);
//                } else {
                return ChronoUnit.DAYS.between(
                        startDate,
                        startDate.plusMonths(moratoriumValue)
                );
//                }
            case "YEARS":
//                if (isActual360) {
//                    return (long) moratoriumValue * 360;
//                } else {
                return ChronoUnit.DAYS.between(
                        startDate,
                        startDate.plusYears(moratoriumValue)
                );
//                }
            default:
                throw new IllegalArgumentException(
                        "Invalid moratorium unit: " + moratoriumUnit
                );
        }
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


    public List<LoanRepaymentScheduleDto> generateLoanRepaymentSchedule(RepaymentScheduleRequestDto request,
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
            // This is to check if any loan term was modified
            LoanTermsDto determinedLoanTerms = commonUtil
                    .determineLoanTerms(loanTermRequest, oldLoanRequest, loanOutstandingBalanceDto);

            if (!determinedLoanTerms.getIsAtLeastOneLoanTermModified()) {
                List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = loanRepaymentScheduleRepository
                        .findAllByLoanIdAndPaymentStatusOrderByDueDateAsc(oldLoanRequest.getLoanId(),
                                LoanRepaymentStatus.NOT_DUE);

                return loanRepaymentScheduleModels.stream()
                        .map(model -> {
                            LoanRepaymentScheduleDto dto = modelMapper.map(model, LoanRepaymentScheduleDto.class);
                            dto.setOpeningPrincialBalance(model.getOpeningPrincipalBalance());
                            dto.setOutstandingPrincialBalance(model.getOutstandingPrincipalBalance());
                            return dto;
                        })
                        .toList();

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


    private LoanRepaymentScheduleDto createScheduleDto(LoanModel loanDetails, LocalDate dueDate, int gracePeriodAddition) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        LoanRepaymentScheduleDto dto = new LoanRepaymentScheduleDto();

        dto.setId(UUID.randomUUID());
        dto.setLoanId(loanDetails.getLoanId());
        dto.setCreatedBy(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
        dto.setCreatedById(userProfile.getId());
        dto.setDateCreated(LocalDateTime.now());
        dto.setLastModifiedBy(userProfile.getEmail());
        dto.setScheduleStartDate(dueDate);
        dto.setDueDate(dueDate);
        dto.setTenantId(userProfile.getTenant_id());
        dto.setCurrency(loanDetails.getCurrency());
        dto.setGracePeriod(dueDate.plusDays(gracePeriodAddition));
        dto.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
        // Initialize balances
        dto.setOutstandingFeesBalance(BigDecimal.ZERO);
        dto.setOutstandingPenaltyBalance(BigDecimal.ZERO);
        dto.setTotalOutstandingBalance(BigDecimal.ZERO);

        return dto;
    }


    public Map<String, Integer> convertToTenorMap(long actualDays, ProductResponseDto product) {
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");

        BigDecimal years = BigDecimal.valueOf(actualDays)
                .divide(BigDecimal.valueOf(daysInYear), 6, RoundingMode.HALF_UP);

        Map<String, Integer> result = new HashMap<>();

        if (years.stripTrailingZeros().scale() <= 0) {
            result.put("YEARS", years.intValue());
            return result;
        }

        BigDecimal months = years.multiply(BigDecimal.valueOf(12));
        if (months.stripTrailingZeros().scale() <= 0) {
            result.put("MONTHS", months.intValue());
            return result;
        }

        BigDecimal weeks = BigDecimal.valueOf(actualDays)
                .divide(BigDecimal.valueOf(7), 6, RoundingMode.HALF_UP);
        if (weeks.stripTrailingZeros().scale() <= 0) {
            result.put("WEEKS", weeks.intValue());
            return result;
        }

        result.put("DAYS", (int) actualDays);
        return result;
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
                        * DAYS_IN_WEEK;
                case MONTHS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue()
                        * DAYS_IN_MONTH;
                case YEARS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue()
                        * CommonUtil.DAYS_IN_YEAR;
            };

            log.info("gracePeriod: {loan details}",
                    productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue());
        }

        log.info("gracePeriod: {}", gracePeriod);
        return gracePeriod;

    }

//    private LocalDate calculateDueDate(LocalDate start, String frequency, int installment, int interval, String intervalUnit, boolean isActual360) {
//        if ("CUSTOM".equals(frequency)) {
//            return calculateCustomDueDate(start, interval * installment, intervalUnit, isActual360);
//        }
//
//        LocalDate dueDate = switch (frequency.toUpperCase()) {
//            case "DAILY" -> start.plusDays(installment);
//            case "WEEKLY" -> start.plusWeeks(installment);
//            case "MONTHLY" -> {
//                LocalDate date = start.plusMonths(installment);
//                // For actual/365 (isActual360 = false), ensure same day of month
//                if (!isActual360) {
//                    int intendedDay = start.getDayOfMonth();
//                    date = adjustToSameDay(date, intendedDay);
//                }
//                yield date;
//            }
//            case "QUARTERLY" -> start.plusMonths(installment * 3L);
//            case "BI_ANNUALLY" -> start.plusMonths(installment * 6L);
//            case "YEARLY" -> start.plusYears(installment);
//            default -> throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
//        };
//
//        return dueDate;
//    }
//
//    private LocalDate calculateCustomDueDate(LocalDate start, int multiplier, String period, boolean isActual360) {
//        LocalDate dueDate = switch (period.toUpperCase()) {
//            case "DAYS" -> start.plusDays(multiplier);
//            case "WEEKS" -> start.plusWeeks(multiplier);
//            case "MONTHS" -> {
//                LocalDate date = start.plusMonths(multiplier);
//                if (!isActual360) {
//                    int intendedDay = start.getDayOfMonth();
//                    date = adjustToSameDay(date, intendedDay);
//                }
//                yield date;
//            }
//            case "QUARTERLY" -> start.plusMonths(multiplier * 3L);
//            case "YEARS" -> start.plusYears(multiplier);
//            default -> throw new IllegalArgumentException("Invalid custom frequency period: " + period);
//        };
//
//        return dueDate;
//    }

    private LocalDate adjustToSameDay(LocalDate date, int dayOfMonth) {
        int lastDay = date.lengthOfMonth();
        int adjustedDay = Math.min(dayOfMonth, lastDay);
        return date.withDayOfMonth(adjustedDay);
    }

    private LocalDate calculateDueDate(LocalDate start, String frequency, int installment, int interval, String intervalUnit, boolean isActual360) {
        if ("CUSTOM".equals(frequency)) {
            return calculateCustomDueDate(start, interval * installment, intervalUnit);
        }

        return switch (frequency.toUpperCase()) {
            case "DAILY" -> start.plusDays(installment);
            case "WEEKLY" -> start.plusWeeks(installment);
            case "MONTHLY" -> start.plusMonths(installment);
            case "QUARTERLY" -> start.plusMonths(installment * 3L);
            case "BI_ANNUALLY" -> start.plusMonths(installment * 6L);
            case "ANNUALLY" -> start.plusYears(installment);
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

    // Unified due date calculation
//    private LocalDate calculateDueDate(
//            LocalDate start,
//            String frequency,
//            int installment,
//            int interval,
//            String customPeriod,
//            boolean isActual360
//    ) {
//        if ("CUSTOM".equalsIgnoreCase(frequency)) {
//            // multiplier = interval × installment
//            return calculateCustomDueDate(
//                    start,
//                    installment * interval,
//                    customPeriod,
//                    isActual360
//            );
//        }
//
//        switch (frequency.toUpperCase()) {
//            case "DAILY":
//                return start.plusDays(installment);
//            case "WEEKLY":
//                return start.plusWeeks(installment);
//            case "MONTHLY":
//                return isActual360
//                        ? start.plusDays((long)installment * 30)
//                        : start.plusMonths(installment);
//            case "QUARTERLY":
//                return isActual360
//                        ? start.plusDays((long)installment * 3 * 30)
//                        : start.plusMonths((long)installment * 3);
//            case "BI_ANNUALLY":
//                return isActual360
//                        ? start.plusDays((long)installment * 6 * 30)
//                        : start.plusMonths((long)installment * 6);
//            case "YEARLY":
//                return isActual360
//                        ? start.plusDays((long)installment * 360)
//                        : start.plusYears(installment);
//            default:
//                throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
//        }
//    }
//
//    private LocalDate calculateCustomDueDate(
//            LocalDate start,
//            int multiplier,
//            String period,
//            boolean isActual360
//    ) {
//        switch (period.toUpperCase()) {
//            case "DAYS":
//                return start.plusDays(multiplier);
//            case "WEEKS":
//                return start.plusWeeks(multiplier);
//            case "MONTHS":
//                return isActual360
//                        ? start.plusDays((long)multiplier * 30)
//                        : start.plusMonths(multiplier);
//            case "QUARTERLY":
//                return isActual360
//                        ? start.plusDays((long)multiplier * 3 * 30)
//                        : start.plusMonths((long)multiplier * 3);
//            case "YEARS":
//                return isActual360
//                        ? start.plusDays((long)multiplier * 360)
//                        : start.plusYears(multiplier);
//            default:
//                throw new IllegalArgumentException("Invalid custom frequency period: " + period);
//        }
//    }

    private void validateLoanDetails(LoanModel loan) {
        if (loan.getRepaymentPattern() == null || loan.getRepaymentFrequency() == null
                || loan.getTenorValue() == 0 || loan.getTenorPeriod() == null) {
            throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
        }
    }

    private BigDecimal calculateDailyRate(BigDecimal annualRatePercent, int daysInYear) {
        BigDecimal rate = annualRatePercent.divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        return rate.divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
    }

    private long computeTotalLoanDays(LocalDate start, int value, String period) {
        return switch (period.toUpperCase()) {
            case "DAYS" -> value;
            case "WEEKS" -> value * DAYS_IN_WEEK;
            case "MONTHS" -> ChronoUnit.DAYS.between(start, start.plusMonths(value));
            case "YEARS" -> ChronoUnit.DAYS.between(start, start.plusYears(value));
            default -> throw new IllegalArgumentException("Invalid tenor period");
        };
    }

    private int calculateTotalRepaymentPeriods(int tenor, String tenorUnit, String frequency, int years, LoanCustomTenorPeriod customPeriod) {

        return switch (tenorUnit.toUpperCase()) {
            case "DAYS" -> (tenor * getPeriodsPerYear(frequency, years, customPeriod)) / years;
            case "WEEKS" -> (tenor * getPeriodsPerYear(frequency, years, customPeriod)) / 52;
            case "MONTHS" -> (tenor * getPeriodsPerYear(frequency, years, customPeriod)) / 12;
            case "YEARS" -> tenor * getPeriodsPerYear(frequency, years, customPeriod);
            default -> throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit);
        };
    }


    /**
     * Calculates the total number of repayment periods based on tenor and repayment frequency.
     * Properly handles different units for tenor and repayment frequency.
     *
     * @param tenor The tenor value (e.g., 6 for "6 weeks")
     * @param tenorUnit The tenor unit (DAYS, WEEKS, MONTHS, QUARTERS, YEARS)
     * @param frequency The repayment frequency (DAILY, WEEKLY, MONTHLY, etc.)
     * @param startDate Loan start date
     * @param endDate Loan end date (calculated from tenor)
     * @param customPeriod Custom period for CUSTOM frequency
     * @return Total number of repayment periods
     */
    private int calculateTotalRepaymentPeriods(
            int tenor,
            String tenorUnit,
            String frequency,
            LocalDate startDate,
            LocalDate endDate,
            LoanCustomTenorPeriod customPeriod
    ) {
        // First, convert the tenor to days for standardization
        int tenorInDays = convertTenorToDays(tenor, tenorUnit);

        // Then calculate how many repayment periods fit within the tenor duration
        int repaymentPeriodInDays = getRepaymentPeriodInDays(frequency, customPeriod);

        // Calculate total periods by dividing tenor days by repayment period days
        int totalPeriods = (int) Math.ceil((double) tenorInDays / repaymentPeriodInDays);

        return Math.max(1, totalPeriods); // Ensure at least 1 period
    }

    /**
     * Converts tenor value and unit to equivalent days.
     *
     * @param tenor The tenor value
     * @param tenorUnit The tenor unit
     * @return Tenor duration in days
     */
    private int convertTenorToDays(int tenor, String tenorUnit) {
        return switch (tenorUnit.toUpperCase()) {
            case "DAYS" -> tenor;
            case "WEEKS" -> tenor * 7;
            case "MONTHS" -> tenor * 30; // Approximate month
            case "QUARTERS" -> tenor * 90; // Approximate quarter (3 months)
            case "BI_ANNUALLY" -> tenor * 180; // Approximate half year (6 months)
            case "YEARS" -> tenor * 360; // Standard banking year
            default -> throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit);
        };
    }

    /**
     * Gets the repayment period duration in days for a given frequency.
     *
     * @param frequency The repayment frequency
     * @param customPeriod Custom period for CUSTOM frequency
     * @return Repayment period duration in days
     */
    private int getRepaymentPeriodInDays(String frequency, LoanCustomTenorPeriod customPeriod) {
        if ("CUSTOM".equalsIgnoreCase(frequency)) {
            return switch (customPeriod) {
                case DAYS -> 1;
                case WEEKS -> 7;
                case MONTHS -> 30;
                case QUARTERS -> 90;
                case YEARS -> 360;
                default -> throw new IllegalArgumentException("Invalid custom period: " + customPeriod);
            };
        }

        return switch (frequency.toUpperCase()) {
            case "DAILY" -> 1;
            case "WEEKLY" -> 7;
            case "MONTHLY" -> 30;
            case "QUARTERLY" -> 90;
            case "BI_ANNUALLY" -> 180;
            case "ANNUALLY" -> 360;
            default -> throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
        };
    }

    /**
     * Alternative method using actual date calculations for more precision.
     * Use this when you need exact date-based calculations.
     *
     * @param tenor The tenor value
     * @param tenorUnit The tenor unit
     * @param frequency The repayment frequency
     * @param startDate Loan start date
     * @param customPeriod Custom period for CUSTOM frequency
     * @return Total number of repayment periods
     */
    private int calculateTotalRepaymentPeriodsExact(
            int tenor,
            String tenorUnit,
            String frequency,
            LocalDate startDate,
            LoanCustomTenorPeriod customPeriod
    ) {
        // Calculate the actual end date based on tenor
        LocalDate endDate = calculateActualEndDate(startDate, tenor, tenorUnit);

        // Count the actual number of repayment periods between start and end date
        return countRepaymentPeriods(startDate, endDate, frequency, customPeriod);
    }

    /**
     * Calculates the actual end date based on tenor and unit.
     *
     * @param startDate Loan start date
     * @param tenor Tenor value
     * @param tenorUnit Tenor unit
     * @return Calculated end date
     */
    private LocalDate calculateActualEndDate(LocalDate startDate, int tenor, String tenorUnit) {
        return switch (tenorUnit.toUpperCase()) {
            case "DAYS" -> startDate.plusDays(tenor);
            case "WEEKS" -> startDate.plusWeeks(tenor);
            case "MONTHS" -> startDate.plusMonths(tenor);
            case "QUARTERS" -> startDate.plusMonths(tenor * 3);
            case "BI_ANNUALLY" -> startDate.plusMonths(tenor * 6);
            case "YEARS" -> startDate.plusYears(tenor);
            default -> throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit);
        };
    }

    /**
     * Counts the actual number of repayment periods between two dates.
     *
     * @param startDate Start date
     * @param endDate End date
     * @param frequency Repayment frequency
     * @param customPeriod Custom period for CUSTOM frequency
     * @return Number of repayment periods
     */
    private int countRepaymentPeriods(
            LocalDate startDate,
            LocalDate endDate,
            String frequency,
            LoanCustomTenorPeriod customPeriod
    ) {
        if ("CUSTOM".equalsIgnoreCase(frequency)) {
            return switch (customPeriod) {
                case DAYS -> (int) ChronoUnit.DAYS.between(startDate, endDate);
                case WEEKS -> (int) ChronoUnit.WEEKS.between(startDate, endDate);
                case MONTHS -> (int) ChronoUnit.MONTHS.between(startDate, endDate);
                case QUARTERS -> (int) ChronoUnit.MONTHS.between(startDate, endDate) / 3;
                case YEARS -> (int) ChronoUnit.YEARS.between(startDate, endDate);
            };
        }

        return switch (frequency.toUpperCase()) {
            case "DAILY" -> (int) ChronoUnit.DAYS.between(startDate, endDate);
            case "WEEKLY" -> (int) ChronoUnit.WEEKS.between(startDate, endDate);
            case "MONTHLY" -> (int) ChronoUnit.MONTHS.between(startDate, endDate);
            case "QUARTERLY" -> (int) ChronoUnit.MONTHS.between(startDate, endDate) / 3;
            case "BI_ANNUALLY" -> (int) ChronoUnit.MONTHS.between(startDate, endDate) / 6;
            case "ANNUALLY" -> (int) ChronoUnit.YEARS.between(startDate, endDate);
            default -> throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
        };
    }

    public LocalDate calculateLoanEndDate(LocalDate startDate, int tenor, String tenorUnit) {
        return switch (tenorUnit.toUpperCase()) {
            case "DAYS" -> startDate.plus(tenor, ChronoUnit.DAYS);
            case "WEEKS" -> startDate.plus(tenor, ChronoUnit.WEEKS);
            case "MONTHS" -> startDate.plus(tenor, ChronoUnit.MONTHS);
            case "YEARS" -> startDate.plus(tenor, ChronoUnit.YEARS);
            default -> throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit);
        };
    }

    public int calculateTotalRepaymentPeriods1(
            int tenor,
            String tenorUnit,
            String frequency,
            int daysInYear,
            LoanCustomTenorPeriod customPeriod,
            LocalDate startDate
    ) {
        LocalDate maturityDate = switch (tenorUnit.toUpperCase()) {
            case "DAYS" -> startDate.plusDays(tenor);
            case "WEEKS" -> startDate.plusWeeks(tenor);
            case "MONTHS" -> startDate.plusMonths(tenor);
            case "YEARS" -> startDate.plusYears(tenor);
            default -> throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit);
        };

        int count = 0;
        LocalDate cursor = startDate;

        int interval = switch (frequency.toUpperCase()) {
            case "DAILY" -> 1;
            case "WEEKLY" -> 7;
            case "BIWEEKLY" -> 14;
            case "MONTHLY" -> 1;
            case "QUARTERLY" -> 3;
            case "YEARLY" -> 12;
            default -> throw new IllegalArgumentException("Unknown frequency: " + frequency);
        };

        while (!cursor.isAfter(maturityDate)) {
            cursor = switch (frequency.toUpperCase()) {
                case "DAILY" -> cursor.plusDays(interval);
                case "WEEKLY", "BIWEEKLY" -> cursor.plusDays(interval);
                case "MONTHLY", "QUARTERLY", "YEARLY", "CUSTOM" -> cursor.plusMonths(interval);
                default -> throw new IllegalArgumentException("Invalid frequency: " + frequency);
            };
            count++;
        }

        return count;
    }


    private int getPeriodsPerYear(
            String frequency,
            int daysPerYear,
            LoanCustomTenorPeriod customPeriod
    ) {
        // First check for CUSTOM
        if ("CUSTOM".equalsIgnoreCase(frequency)) {
            return switch (customPeriod) {
                case DAYS     -> daysPerYear;
                case WEEKS    -> 52;
                case MONTHS   -> 12;
                case QUARTERS -> 4;
                case YEARS    -> 1;
            };
        }
        return switch (frequency.toUpperCase()) {
            case "DAILY"        -> daysPerYear;
            case "WEEKLY"       -> 52;
            case "MONTHLY"      -> 12;
            case "QUARTERLY"    -> 4;
            case "BI_ANNUALLY"  -> 2;
            case "ANNUALLY"       -> 1;
            default -> throw new IllegalArgumentException(
                    "Invalid repayment frequency: " + frequency
            );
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

    private FiscalPeriodResponseDto.FiscalPeriodResponseData fiscalPeriodByDateCount(LoanModel loanDetailDto, LocalDate startDate, long totalLoanDay) {
        FiscalPeriodRequestDto requestDto = new FiscalPeriodRequestDto();
        requestDto.setStart_date(String.valueOf(startDate));
        requestDto.setEnd_date(String.valueOf(startDate.plusDays(totalLoanDay)));
        try {
            String token = CommonUtil.getCurrentUserToken();
            ResponseEntity<FiscalPeriodResponseDto> responseDto = fiscalPeriodClient.fiscalPeriodByDateCount(requestDto, "Bearer "+ token);
            if(responseDto.getStatusCode().value() == 200 && Objects.requireNonNull(responseDto.getBody()).isSuccess()){
                return responseDto.getBody().getData();
            }else {
                throw new BadRequestException("Error retrieving fiscal period details for Loan Request ID: "
                        + loanDetailDto.getLoanId());            }

        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error retrieving fiscal period details: " + e.getMessage());
            throw new BadRequestException("Error retrieving fiscal period details for Loan Request ID: "
                    + loanDetailDto.getLoanId());
        }
    }


}
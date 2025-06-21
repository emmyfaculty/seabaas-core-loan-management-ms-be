package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.request.PricingConfiguration;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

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
    Map<String, String> changedFields = new HashMap<>();
    @Autowired
    private LoggerUtil log;

    @Autowired
    public LoanRepaymentScheduleServiceV1(LoanRepository loanRepository,
                                          RetrieveProductCreditFactoryDetails productDetails,
                                          LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil,
                                          AuditLogPublisherService auditLogPublisherService, LoanRequestRepository loanRequestRepository,
                                          LoanTranchRepository loanTranchRepository) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.loanRequestRepository = loanRequestRepository;
        this.productDetails = productDetails;
        this.loanTranchRepository = loanTranchRepository;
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

        if (loanDetails.isTranchedDisbursementEnabled()) {
            loanPrincipal = totalDisbursedAmount;
        }

        if (loanDetails.getInterestValueScheduledDate() != null && loanDetails.getInterestValueEffectiveDate()
                .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
            startDate = LocalDate.from(loanDetails.getInterestValueScheduledDate().toLocalDateTime());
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


    private List<LoanRepaymentScheduleDto> processFixedPayment(LoanModel loanDetails, LocalDate startDate, BigDecimal loanPrincipal) {


        // Get product details
        ProductResponseDto product = getProduct(loanDetails);
        int gracePeriod = getGracePeriodInDays(product);
        Map<String, Object> computeDays = getComputeDays(product);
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
            moratoriumDays = getMoratoriumUnit(moratoriumUnit, moratoriumValue, startDate, isActual360);
        }

        boolean moratoriumIncluded = hasMoratorium &&
                loanDetails.getMoratoriumDuration() != null &&
                MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());

        int totalPeriods = calculateTotalRepaymentPeriods(loanDetails.getTenorValue(), loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(), daysInYear,
                loanDetails.getCustomTenorDuration());

        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();

        if (hasMoratorium && !moratoriumIncluded) {
            String moratoriumUnit = loanDetails.getMoratoriumPeriod().toUpperCase();
            int moratoriumValue = loanDetails.getMoratoriumValue();
            LocalDate moratoriumDate = startDate;

            for (int i = 0; i < moratoriumValue; i++) {
                // Compute next moratorium due date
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
                moratoriumDto.setOutstandingInterestBalance(loanPrincipal);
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
                // For Actual/365 and other frequencies: Use exact calendar calculation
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
            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
                daysBetween  = DAYS_IN_MONTH;
            }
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


        long totalDays = periodDays.stream().mapToLong(Long::longValue).sum();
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

                dto.setPrincipal(principalForPeriod);
                dto.setInterest(interestForPeriod);
                dto.setTotalAmount(principalForPeriod.add(interestForPeriod));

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


    private List<LoanRepaymentScheduleDto> processFixedReducing(LoanModel loanDetails, LocalDate startDate, BigDecimal loanPrincipal) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();

        ProductResponseDto product = getProduct(loanDetails);
        Map<String,Object> computeDays = getComputeDays(product);
        int gracePeriod = getGracePeriodInDays(product);
        int daysInYear  = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());

        // Initial setup
        BigDecimal ratePerAnnum = loanDetails.getInterestRate().divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        BigDecimal dailyRate = ratePerAnnum.divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getCustomTenor()
                : 1;
//        String intervalUnit = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
//                ? loanDetails.getCustomTenorDuration().name()
//                : loanDetails.getRepaymentFrequency().name();

        int totalPeriods = calculateTotalRepaymentPeriods(
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(), daysInYear,
                loanDetails.getCustomTenorDuration());


        // Calculate period dates and days
        List<LocalDate> dueDates = new ArrayList<>();
        List<Long> periodDays = new ArrayList<>();
        List<Long> effectiveDays = new ArrayList<>();
        LocalDate currentDate = startDate;



        int fixedDueDay = startDate.getDayOfMonth();

        for (int i = 0; i < totalPeriods; i++) {
            LocalDate dueDate;
            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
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
                // For Actual/365 and other frequencies: Use exact calendar calculation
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
            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
                daysBetween  = DAYS_IN_MONTH;
            }
            periodDays.add(daysBetween);
            effectiveDays.add(daysBetween);
            currentDate = dueDate;
        }

//        for (int i = 0; i < totalPeriods; i++) {
//            LocalDate dueDate = calculateDueDate(currentDate, loanDetails.getRepaymentFrequency().name(), 1, interval, loanDetails.getTenorPeriod().name(), isActual360);
//            dueDates.add(dueDate);
//            long days = ChronoUnit.DAYS.between(currentDate, dueDate);
//            periodDays.add(days);
//            effectiveDays.add(days);
//            currentDate = dueDate;
//
//            long daysBetween =  ChronoUnit.DAYS.between(currentDate, dueDate);
//            if (isActual360 && "MONTHLY".equals(loanDetails.getRepaymentFrequency().name())) {
//                daysBetween  = DAYS_IN_MONTH;
//            }
//        }

        long moratoriumDays = 0;
        boolean hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq()) &&
                loanDetails.getMoratoriumValue() != null &&
                loanDetails.getMoratoriumPeriod() != null;

        if (hasMoratorium) {
            String moratoriumUnit = loanDetails.getMoratoriumPeriod().toUpperCase();
            int moratoriumValue = loanDetails.getMoratoriumValue();
            moratoriumDays = getMoratoriumUnit(moratoriumUnit, moratoriumValue, startDate, isActual360);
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
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), gracePeriod);

            if (skipPeriod.get(i)) {
                dto.setPrincipal(BigDecimal.ZERO);
                dto.setInterest(BigDecimal.ZERO);
                dto.setTotalAmount(BigDecimal.ZERO);
            } else {
                long days = effectiveDays.get(i);
                BigDecimal interestForPeriod = dailyRate
                        .multiply(outstandingPrincipal)
                        .multiply(BigDecimal.valueOf(days))
                        .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

                dto.setPrincipal(principalPerPeriod.setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN));
                dto.setInterest(interestForPeriod);
                dto.setTotalAmount(dto.getPrincipal().add(dto.getInterest()));
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                outstandingPrincipal = outstandingPrincipal.subtract(principalPerPeriod);
            }

            dto.setOutstandingInterestBalance(roundBigDecimalAmount(outstandingPrincipal));
            dto.setScheduleStartDate(startDate);
            if(i > 0) {
                dto.setScheduleStartDate(dto.getDueDate());
            }
            schedule.add(dto);
        }

        return schedule;
    }





    private List<LoanRepaymentScheduleDto> processBulletRePayment(LoanModel loanDetails, LocalDate startDate, BigDecimal loanPrincipal) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();

        ProductResponseDto product = getProduct(loanDetails);
        int gracePeriod = getGracePeriodInDays(product);
        Map<String,Object> computeDays = getComputeDays(product);
        int daysInYear  = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = interestComputeType.equals(DayCountConvention.ACTUAL_360.name());

        BigDecimal ratePerAnnum = loanDetails.getInterestRate()
                .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        BigDecimal dailyRate = ratePerAnnum
                .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int totalPeriods = calculateTotalRepaymentPeriods(
                loanDetails.getTenorValue(),
                loanDetails.getTenorPeriod().name(),
                loanDetails.getRepaymentFrequency().name(),daysInYear,
                loanDetails.getCustomTenorDuration()
        );

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getCustomTenor()
                : 1;

        List<LocalDate> dueDates = new ArrayList<>();
        List<Long> periodDays = new ArrayList<>();
        List<Long> effectiveDays = new ArrayList<>();
        List<Boolean> skipPeriod = new ArrayList<>(Collections.nCopies(totalPeriods, false));

        for (int i = 0; i < totalPeriods; i++) {
            LocalDate next = calculateDueDate(
                    startDate,
                    loanDetails.getRepaymentFrequency().name(),
                    interval,
                    "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                            ? loanDetails.getCustomTenor()
                            : 1,
//                    "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
//                            ? loanDetails.getCustomTenorDuration().name()
//                            : loanDetails.getRepaymentFrequency().name()
                    loanDetails.getTenorPeriod().name(),
                    isActual360
            );
            dueDates.add(next);

            long days = ChronoUnit.DAYS.between(startDate, next);
            long computedDays = isActual360  ? 30 : days;
            periodDays.add(computedDays);
            effectiveDays.add(computedDays);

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
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), gracePeriod);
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

            dto.setOutstandingInterestBalance(roundBigDecimalAmount(outstandingPrincipal));
            dto.setScheduleStartDate(startDate);
            schedule.add(dto);
        }

        return schedule;
    }


    private long getMoratoriumUnit(
            String moratoriumUnit,
            int    moratoriumValue,
            LocalDate startDate,
            boolean isActual360
    ) {
        switch (moratoriumUnit) {
            case "DAYS":
                return moratoriumValue;
            case "WEEKS":
                return (long) moratoriumValue * DAYS_IN_WEEK;
            case "MONTHS":
                if (isActual360) {
                    return (long) moratoriumValue * (360 / 12);
                } else {
                    return ChronoUnit.DAYS.between(
                            startDate,
                            startDate.plusMonths(moratoriumValue)
                    );
                }
            case "YEARS":
                if (isActual360) {
                    return (long) moratoriumValue * 360;
                } else {
                    return ChronoUnit.DAYS.between(
                            startDate,
                            startDate.plusYears(moratoriumValue)
                    );
                }
            default:
                throw new IllegalArgumentException(
                        "Invalid moratorium unit: " + moratoriumUnit
                );
        }
    }


    private Map<String, Object> getComputeDays(ProductResponseDto product) {
        PricingConfiguration cfg = product.getResponseData().getPricingConfiguration();
        String raw = cfg.getIntComputeDays();
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException(String.format(
                    "Invalid pricing configuration '%s' for product %s",
                    raw, product.getResponseData().getId()
            ));
        }

        // first, determine days-per-year
        final int yearDays;
          String computeType = DayCountConvention.ACTUAL_365.name();
        switch (raw) {
            case "Actual/360":
                yearDays = 360;
                computeType =  DayCountConvention.ACTUAL_360.name();
                break;
            case "Actual/365":
                yearDays = 365;
                break;
            case "Actual/Actual":
            case "30E/360":
                yearDays = Year.now().length();
                break;
            default:
                String[] parts = raw.split("/");
                if (parts.length == 2) {
                    try {
                        yearDays = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException e) {
                        log.error("Error parsing '{}' for product {}", raw, product.getResponseData().getId());
                        throw new BadRequestException(String.format(
                                "Invalid pricing configuration '%s' for product %s",
                                raw, product.getResponseData().getId()
                        ));
                    }
                } else {
                    throw new BadRequestException(String.format(
                            "Invalid pricing configuration '%s' for product %s",
                            raw, product.getResponseData().getId()
                    ));
                }
        }

        // then compute days-per-month (integer division)


        return Map.of(
                "year",  yearDays,
                "computeType", computeType
        );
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
        dto.setOutstandingInterestBalance(BigDecimal.ZERO);
        dto.setOutstandingFeesBalance(BigDecimal.ZERO);
        dto.setOutstandingPenaltyBalance(BigDecimal.ZERO);
        dto.setTotalOutstandingBalance(BigDecimal.ZERO);

        return dto;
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
            case "YEARLY"       -> 1;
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
}
package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.fiscalperiod.FiscalPeriodClient;
import co.peerless.seabaas.client.fiscalperiod.FiscalPeriodRequestDto;
import co.peerless.seabaas.client.fiscalperiod.FiscalPeriodResponseDto;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.*;
import co.peerless.seabaas.dto.request.CustomRepaymentDateRange;
import co.peerless.seabaas.dto.request.RepaymentScheduleRequestDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.DayCountConvention;
import co.peerless.seabaas.enums.DisbursementMethodEnum;
import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.MoratoriumTypeEnum;
import co.peerless.seabaas.enums.TrancheRepaymentStrategy;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.LoggerUtil;
import co.peerless.seabaas.util.SpringContext;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_MONTH;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_WEEK;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_YEAR;
import static co.peerless.seabaas.util.CommonUtil.DECIMAL_RESOLUTION;
import static co.peerless.seabaas.util.CommonUtil.MONTHS_IN_YEAR;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;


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
    private final FiscalPolicyService fiscalPolicyService;
    private final CamsService camsService;

    @Value("${isFiscalPeriodEnabled}")
    private boolean isFiscalPeriodEnabled;

    @Value("${lm.repayment-start-date-behavior:DEFAULT}")
    private co.peerless.seabaas.enums.RepaymentStartDateBehavior defaultRepaymentStartDateBehavior;

    @Value("${lm.add-accrued-interest-to-interest-on-modification:false}")
    private boolean addAccruedInterestToInterestOnModification;

    Map<String, String> changedFields = new HashMap<>();
    @Autowired
    private LoggerUtil log;

    @Autowired
    public LoanRepaymentScheduleServiceV1(LoanRepository loanRepository,
                                          RetrieveProductCreditFactoryDetails productDetails,
                                          LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil,
                                          AuditLogPublisherService auditLogPublisherService, LoanRequestRepository loanRequestRepository,
                                          LoanTranchRepository loanTranchRepository, LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, CommonUtil commonUtil, ModelMapper modelMapper, FiscalPeriodClient fiscalPeriodClient, FiscalPolicyService fiscalPolicyService, CamsService camsService) {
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
        this.fiscalPolicyService = fiscalPolicyService;
        this.camsService = camsService;
    }


    public List<LoanRepaymentScheduleDto> generateLoanRepaymentSchedule(UUID loanId,
                                                                        Boolean isLoanRequest,
                                                                        Boolean isLoanModification, Boolean isPartialLiquidation, Boolean moveAccrualsToNewSchedule) {

        LoanModel loanOptional = null;
        LoanRequestModel reqOptional = null;
        ;

        if (isLoanRequest) {
            log.info("Loan Request ID: {}", loanId);
            reqOptional = loanRequestRepository.findById(loanId).orElseThrow(() -> new BadRequestException("Loan request not found"));

        } else {
            log.info("Loan ID: {}", loanId);
            loanOptional = loanRepository.findById(loanId).orElseThrow(() -> new BadRequestException("Loan not found"));
        }


        if (!(loanOptional == null)) {
            isLoanModification = LoanRequestType.RESTRUCTURING.equals(loanOptional.getLoanRequestType()) || isLoanModification;

            if (loanOptional.isCreditLine()) {
                // credit line does not have a repayment schedule, so return an empty schedule.
                return List.of(new LoanRepaymentScheduleDto[0]);
            }
            if (isInvalidScheduleLoanDetails(loanOptional)) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            if (loanOptional.isTranchedDisbursementEnabled()) {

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

                    return generateLoanRepaymentSchedule(loanOptional, isLoanRequest, isLoanModification,
                            isPartialLiquidation, moveAccrualsToNewSchedule, totalDisbursedAmount[0]);
                }

            } else {
                return generateLoanRepaymentSchedule(loanOptional, isLoanRequest,
                        isLoanModification, isPartialLiquidation, moveAccrualsToNewSchedule, BigDecimal.ZERO);
            }

        } else if (!(reqOptional == null)) {
            isLoanModification = LoanRequestType.RESTRUCTURING.equals(reqOptional.getLoanRequestType()) || isLoanModification;

            LoanModel loanDetails = new LoanModel();

            BeanUtils.copyProperties(reqOptional, loanDetails);
            loanDetails.setRequestId(reqOptional.getRequestId());

            if (loanDetails.isCreditLine()) {
                // credit line does not have a repayment schedule, so return an empty schedule.
                return List.of(new LoanRepaymentScheduleDto[0]);
            }
            if (isInvalidScheduleLoanDetails(loanDetails)) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            if (loanDetails.isTranchedDisbursementEnabled()) {

                List<LoanTranchModel> tranches = loanTranchRepository.findAllByRequestId(loanId);

                if (tranches == null || tranches.isEmpty()) {
                    log.info("No tranches found for loan with loan request ID {}", loanId);
                    return List.of(new LoanRepaymentScheduleDto[0]);
                } else {

                    BigDecimal[] totalDisbursedAmount = {BigDecimal.ZERO};
                    totalDisbursedAmount[0] = resolveTranchePreviewPrincipal(loanDetails, tranches);
                    if (loanDetails.getInterestValueScheduledDate() == null) {
                        LocalDateTime previewStartDate = resolveTranchePreviewStartDate(loanDetails, tranches);
                        if (previewStartDate != null) {
                            loanDetails.setInterestValueScheduledDate(Timestamp.valueOf(previewStartDate));
                        }
                    }
                    List<LoanRepaymentScheduleDto> generatedSchedule = generateLoanRepaymentSchedule(loanDetails, isLoanRequest, isLoanModification,
                            isPartialLiquidation, moveAccrualsToNewSchedule, totalDisbursedAmount[0]);
                    if (TrancheRepaymentStrategy.AFTER_FIRST_TRANCHE.equals(loanDetails.getTrancheRepaymentStrategy())) {
                        return applyAfterFirstTrancheScheduleProjection(generatedSchedule, tranches);
                    }
                    return generatedSchedule;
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




    public List<LoanRepaymentScheduleDto> generateLoanRepaymentScheduleForModification(LoanModel loanDetails,
                                                                                       Boolean isLoanRequest,
                                                                                       Boolean isLoanModification,
                                                                                       Boolean moveAccrualsToNewSchedule) {
        return generateLoanRepaymentSchedule(loanDetails, isLoanRequest, isLoanModification,
                false, moveAccrualsToNewSchedule, loanDetails.getPrincipal());
    }

    public List<LoanRepaymentScheduleDto> generateLoanRepaymentScheduleForTrancheDisbursement(
            UUID loanId,
            BigDecimal newlyDisbursedAmount
    ) {
        LoanModel loanDetails = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan not found"));

        if (!loanDetails.isTranchedDisbursementEnabled()) {
            return generateLoanRepaymentSchedule(loanId, false, false, false, false);
        }

        List<LoanRepaymentScheduleModel> existingSchedules =
                loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loanId);

        List<LoanTranchModel> tranches = loanTranchRepository.findAllByLoanId(loanId);

        BigDecimal disbursedAmount = tranches.stream()
                .filter(tranche -> DisbursementStatusEnum.DISBURSED.equals(tranche.getDisbursementStatus()))
                .map(LoanTranchModel::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalTrancheAmount = tranches.stream()
                .map(LoanTranchModel::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (!existingSchedules.isEmpty()
                && (TrancheRepaymentStrategy.AFTER_FULL_DISBURSEMENT.equals(loanDetails.getTrancheRepaymentStrategy())
                || TrancheRepaymentStrategy.AFTER_FIRST_TRANCHE.equals(loanDetails.getTrancheRepaymentStrategy()))) {
            return existingSchedules.stream()
                    .map(model -> modelMapper.map(model, LoanRepaymentScheduleDto.class))
                    .toList();
        }

        if (existingSchedules.isEmpty()) {
            BigDecimal initialPrincipal = (TrancheRepaymentStrategy.AFTER_FULL_DISBURSEMENT.equals(loanDetails.getTrancheRepaymentStrategy())
                    || TrancheRepaymentStrategy.AFTER_FIRST_TRANCHE.equals(loanDetails.getTrancheRepaymentStrategy()))
                    ? totalTrancheAmount
                    : disbursedAmount;
            List<LoanRepaymentScheduleDto> generatedSchedule = generateLoanRepaymentSchedule(
                    loanDetails,
                    true,
                    false,
                    false,
                    false,
                    initialPrincipal
            );
            if (TrancheRepaymentStrategy.AFTER_FIRST_TRANCHE.equals(loanDetails.getTrancheRepaymentStrategy())) {
                generatedSchedule = applyAfterFirstTrancheScheduleProjection(generatedSchedule, tranches);
            }
            updateLoanRepaymentSchedule(loanId, generatedSchedule, loanDetails,
                    resolveTrancheScheduleStartDate(loanDetails), false, false);
            return generatedSchedule;
        }

        LoanOutstandingBalanceDto outstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loanDetails, true);
        BigDecimal recalculationPrincipal = outstandingBalanceDto.getTotalPrincipalOwed();

        return generateLoanRepaymentSchedule(
                loanDetails,
                false,
                true,
                false,
                true,
                recalculationPrincipal
        );
    }

    private LocalDate resolveTrancheScheduleStartDate(LoanModel loanDetails) {
        if (loanDetails.getTrancheRepaymentStrategy() == null) {
            return null;
        }

        if (loanDetails.getInterestValueScheduledDate() != null) {
            return loanDetails.getInterestValueScheduledDate().toLocalDateTime().toLocalDate();
        }

        List<LoanTranchModel> tranches;
        if (loanDetails.getLoanId() != null) {
            tranches = loanTranchRepository.findAllByLoanId(loanDetails.getLoanId());
        } else if (loanDetails.getRequestId() != null) {
            tranches = loanTranchRepository.findAllByRequestId(loanDetails.getRequestId());
        } else {
            return null;
        }

        LocalDateTime trancheStartDateTime = resolveTranchePreviewStartDate(loanDetails, tranches);
        return trancheStartDateTime != null ? trancheStartDateTime.toLocalDate() : null;
    }

    private BigDecimal resolveTranchePreviewPrincipal(LoanModel loanDetails, List<LoanTranchModel> tranches) {
        if (tranches == null || tranches.isEmpty()) {
            return BigDecimal.ZERO;
        }

        return tranches.stream()
                .map(LoanTranchModel::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private LocalDateTime resolveTranchePreviewStartDate(LoanModel loanDetails, List<LoanTranchModel> tranches) {
        List<LoanTranchModel> orderedTranches = resolveOrderedTranches(tranches);
        if (orderedTranches.isEmpty()) {
            return null;
        }

        if (TrancheRepaymentStrategy.AFTER_FULL_DISBURSEMENT.equals(loanDetails.getTrancheRepaymentStrategy())) {
            return orderedTranches.get(orderedTranches.size() - 1).getScheduledDisbursementDate();
        }

        return orderedTranches.get(0).getScheduledDisbursementDate();
    }

    private List<LoanTranchModel> resolveOrderedTranches(List<LoanTranchModel> tranches) {
        return tranches.stream()
                .filter(tranche -> tranche.getScheduledDisbursementDate() != null)
                .sorted((left, right) -> {
                    int compareDates = left.getScheduledDisbursementDate().compareTo(right.getScheduledDisbursementDate());
                    if (compareDates != 0) {
                        return compareDates;
                    }
                    Integer leftId = left.getTranchId() == null ? Integer.MAX_VALUE : left.getTranchId();
                    Integer rightId = right.getTranchId() == null ? Integer.MAX_VALUE : right.getTranchId();
                    return leftId.compareTo(rightId);
                })
                .toList();
    }

    // AFTER_FIRST_TRANCHE keeps the generated schedule dates intact and only projects tranche injections
    // into the row-by-row balances using the rule: scheduleStartDate < trancheDate <= dueDate.
    private List<LoanRepaymentScheduleDto> applyAfterFirstTrancheScheduleProjection(
            List<LoanRepaymentScheduleDto> generatedSchedule,
            List<LoanTranchModel> tranches
    ) {
        if (generatedSchedule == null || generatedSchedule.isEmpty()) {
            return generatedSchedule;
        }

        List<LoanTranchModel> orderedTranches = resolveOrderedTranches(tranches);
        if (orderedTranches.isEmpty()) {
            return generatedSchedule;
        }

        BigDecimal[] injectionsByRow = mapTrancheInjectionsToScheduleRows(generatedSchedule, orderedTranches);
        BigDecimal priorClosingBalance = BigDecimal.ZERO;

        for (int i = 0; i < generatedSchedule.size(); i++) {
            LoanRepaymentScheduleDto row = generatedSchedule.get(i);
            BigDecimal injectedAmount = injectionsByRow[i] == null ? BigDecimal.ZERO : injectionsByRow[i];
            BigDecimal openingBalance = i == 0
                    ? injectedAmount
                    : priorClosingBalance.add(injectedAmount);

            BigDecimal baseOpeningBalance = row.getOpeningPrincialBalance() == null
                    ? BigDecimal.ZERO
                    : row.getOpeningPrincialBalance();
            BigDecimal adjustedPrincipal = scaleRowValue(row.getPrincipal(), baseOpeningBalance, openingBalance);
            BigDecimal adjustedInterest = scaleRowValue(row.getInterest(), baseOpeningBalance, openingBalance);
            BigDecimal adjustedDeferredInterest = scaleRowValue(row.getDeferredInterest(), baseOpeningBalance, openingBalance);

            if (adjustedPrincipal.compareTo(openingBalance) > 0) {
                adjustedPrincipal = openingBalance;
            }

            BigDecimal closingBalance = openingBalance.subtract(adjustedPrincipal);
            if (closingBalance.compareTo(BigDecimal.ZERO) < 0) {
                closingBalance = BigDecimal.ZERO;
            }

            row.setOpeningPrincialBalance(roundBigDecimalAmount(openingBalance));
            row.setPrincipal(roundBigDecimalAmount(adjustedPrincipal));
            row.setInterest(roundBigDecimalAmount(adjustedInterest));
            row.setDeferredInterest(roundBigDecimalAmount(adjustedDeferredInterest));
            row.setTotalAmount(roundBigDecimalAmount(adjustedPrincipal.add(adjustedInterest).add(adjustedDeferredInterest)));
            row.setOutstandingPrincialBalance(roundBigDecimalAmount(closingBalance));
            row.setClosingPrincipalBalance(roundBigDecimalAmount(closingBalance));
            row.setTotalOutstandingBalance(roundBigDecimalAmount(closingBalance));

            priorClosingBalance = closingBalance;
        }

        return generatedSchedule;
    }

    private BigDecimal[] mapTrancheInjectionsToScheduleRows(
            List<LoanRepaymentScheduleDto> schedule,
            List<LoanTranchModel> orderedTranches
    ) {
        BigDecimal[] injectionsByRow = new BigDecimal[schedule.size()];
        for (int i = 0; i < injectionsByRow.length; i++) {
            injectionsByRow[i] = BigDecimal.ZERO;
        }

        for (LoanTranchModel tranche : orderedTranches) {
            LocalDate trancheDate = tranche.getScheduledDisbursementDate().toLocalDate();
            int rowIndex = resolveScheduleRowIndex(schedule, trancheDate);
            if (rowIndex >= 0) {
                injectionsByRow[rowIndex] = injectionsByRow[rowIndex].add(
                        tranche.getAmount() == null ? BigDecimal.ZERO : tranche.getAmount()
                );
            }
        }

        return injectionsByRow;
    }

    private int resolveScheduleRowIndex(List<LoanRepaymentScheduleDto> schedule, LocalDate trancheDate) {
        for (int i = 0; i < schedule.size(); i++) {
            LoanRepaymentScheduleDto row = schedule.get(i);
            if (row.getScheduleStartDate() == null || row.getDueDate() == null) {
                continue;
            }

            // The first tranche anchors the first row even when its date equals the first schedule start date.
            if (i == 0 && !trancheDate.isAfter(row.getDueDate())) {
                return i;
            }

            if (row.getScheduleStartDate().isBefore(trancheDate)
                    && (trancheDate.isEqual(row.getDueDate()) || trancheDate.isBefore(row.getDueDate()))) {
                return i;
            }
        }

        return schedule.size() - 1;
    }

    private BigDecimal scaleRowValue(BigDecimal baseValue, BigDecimal baseOpeningBalance, BigDecimal adjustedOpeningBalance) {
        if (baseValue == null || adjustedOpeningBalance == null) {
            return BigDecimal.ZERO;
        }
        if (baseOpeningBalance == null || baseOpeningBalance.compareTo(BigDecimal.ZERO) <= 0) {
            return baseValue;
        }

        return baseValue.multiply(adjustedOpeningBalance)
                .divide(baseOpeningBalance, CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
    }


    public List<LoanRepaymentScheduleDto> generateLoanRepaymentSchedule(LoanModel loanDetails,
                                                                        Boolean isLoanRequest,
                                                                        Boolean isLoanModification,
                                                                        Boolean isPartialLiquidation,
                                                                        Boolean moveAccrualsToNewSchedule,
                                                                        BigDecimal totalDisbursedAmount) {

        validateLoanDetails(loanDetails, isLoanRequest);
        LocalDate businessDate = getAndValidateBusinessDate();
        LocalDate startDate = businessDate;
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        BigDecimal loanPrincipal = loanDetails.getPrincipal();

        if (!isLoanModification && loanDetails.getDisburseDate() != null && loanDetails.getDisburseMethod().equals(DisbursementMethodEnum.SCHEDULED_DISBURSEMENT_DATE)) {
            startDate = LocalDate.from(loanDetails.getDisburseDate().toLocalDateTime());
        }
        if (!isLoanModification && loanDetails.isTranchedDisbursementEnabled()) {
            LocalDate trancheScheduleStartDate = resolveTrancheScheduleStartDate(loanDetails);
            if (trancheScheduleStartDate != null) {
                startDate = trancheScheduleStartDate;
            }
        }
        if (!isLoanModification && loanDetails.getInterestValueScheduledDate() != null) {
            startDate = LocalDate.from(loanDetails.getInterestValueScheduledDate().toLocalDateTime());
        }
        if (loanDetails.getRepaymentStartDateBehavior() == null) {
            loanDetails.setRepaymentStartDateBehavior(defaultRepaymentStartDateBehavior);
        }

        ProductResponseDto product = getProduct(loanDetails);

        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        String interestComputeType = (String) computeDays.get("computeType");

        // Create schedule generation context
        ScheduleGenerationContext scheduleContext;

        if (isLoanModification) {
            boolean isTrancheScheduleRegeneration = loanDetails.isTranchedDisbursementEnabled()
                    && LoanRequestType.BOOKING.equals(loanDetails.getLoanRequestType());
            // Determine cycle anchor for modification (use repaymentStartDate with fallback)
            LocalDate cycleAnchor = isTrancheScheduleRegeneration
                    ? resolveTrancheScheduleStartDate(loanDetails)
                    : loanDetails.getRepaymentStartDate();

            if (cycleAnchor == null && loanDetails.getLoanId() != null) {
                cycleAnchor = resolveCycleAnchorFromSavedSchedule(
                        loanDetails.getLoanId(),
                        loanDetails.getRepaymentFrequency(),
                        loanDetails.getCustomTenor() != null ? loanDetails.getCustomTenor() : 0,
                        loanDetails.getCustomTenorDuration()
                );
            }

            if (cycleAnchor == null && loanDetails.getInterestValueScheduledDate() != null) {
                cycleAnchor = LocalDate.from(loanDetails.getInterestValueScheduledDate().toLocalDateTime());
            }

            if (cycleAnchor == null && loanDetails.getDisburseDate() != null) {
                cycleAnchor = loanDetails.getDisburseDate().toLocalDateTime().toLocalDate();
            }
            // Fallback to the first saved repayment schedule cycle anchor, then disburseDate, if repaymentStartDate is null


            if (cycleAnchor == null) {
                throw new BadRequestException(
                        "Repayment start date, interest value scheduled date, saved repayment schedule start date/due date, or disburse date is required."
                );
            }

            if (isTrancheScheduleRegeneration
                    && TrancheRepaymentStrategy.AFTER_FIRST_TRANCHE.equals(loanDetails.getTrancheRepaymentStrategy())) {
                startDate = cycleAnchor;
            }

            // Validate not during moratorium
            if (!isTrancheScheduleRegeneration
                    && loanDetails.getIsMoratoriumReq() != null
                    && loanDetails.getIsMoratoriumReq()) {
                throw new BadRequestException(
                        "Loan modification during active moratorium period is not supported"
                );
            }

            // Validate not using custom/slab schedules
//            if (!isTrancheScheduleRegeneration
//                    && loanDetails.getLoanRequestType().equals(LoanRequestType.MODIFICATION)
//                    && loanDetails.getIsSlab() != null
//                    && loanDetails.getIsSlab()) {
//                throw new BadRequestException(
//                        "Loan modification not supported for custom slab-based schedules. " +
//                                "Use the custom date range mechanism for modifications."
//                );
//            }


            LocalDate endDate = null;
            if (loanDetails.getLoanMaturityDate() != null) {
                endDate = loanDetails.getLoanMaturityDate().toLocalDateTime().toLocalDate();
            }

            if (endDate == null || !endDate.isAfter(startDate)) {
                endDate = calculateEndDate(
                        cycleAnchor,
                        loanDetails.getTenorValue(),
                        loanDetails.getTenorPeriod().name(),
                        interestComputeType
                );
            }


            // Calculate next scheduled due date based on original cycle
            LocalDate nextDueDate = calculateNextScheduledDueDate(
                    startDate,  // Current business date (modification date)
                    cycleAnchor,
                    loanDetails.getRepaymentFrequency(),
                    endDate,
                    loanDetails.getCustomTenor() != null ? loanDetails.getCustomTenor() : 0,
                    loanDetails.getCustomTenorDuration()
            );

            // Calculate partial period days
            int partialDays = (int) ChronoUnit.DAYS.between(startDate, nextDueDate);

            // Create modification context
            scheduleContext = new ScheduleGenerationContext(nextDueDate, partialDays);
        } else {
            boolean isInterestBackdated = loanDetails.getInterestValueScheduledDate() != null && startDate.isBefore(businessDate);
            if (isInterestBackdated) {
                // Backdated interest value date should extend only the first period.
                // Tenor/maturity remains anchored to current business date.
                scheduleContext = ScheduleGenerationContext.forBackdatedStart(businessDate);
            } else {
                // Normal loan - no partial period
                scheduleContext = new ScheduleGenerationContext();
            }
        }

        if (loanDetails.isTranchedDisbursementEnabled()) {
            loanPrincipal = totalDisbursedAmount;
        }

        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();


        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {
            schedule = processFixedPayment(loanDetails, startDate, loanPrincipal, product, scheduleContext);
        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {
            schedule = processReducingBalance(loanDetails, startDate, loanPrincipal, product, scheduleContext);
        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {
            schedule = processBulletRePayment(loanDetails, startDate, loanPrincipal, product, scheduleContext);
        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.EQUAL_PRINCIPAL)) {
            schedule = processPrincipalRepayment(loanDetails, startDate, loanPrincipal, product, scheduleContext);
        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                    "", "", LocalDateTime.now(),
                    "Generate repayment schedule", "", "", "",
                    loanDetails.getLoanAccount(), loanDetails.getPrincipal().toString(),
                    loanDetails.getProductName(), loanDetails.getCustomerNumber(), loanDetails.getAcctNo(),
                    httpServletRequest);

//            if (!isLoanRequest) {
//                updateLoanRepaymentSchedule(loanDetails.getLoanId(), schedule, loanDetails,
//                        startDate, moveAccrualsToNewSchedule);
//            }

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
                    startDate, moveAccrualsToNewSchedule, isLoanModification);
        }

        if (isLoanRequest && Boolean.TRUE.equals(isLoanModification)
                &&  moveAccrualsToNewSchedule && loanDetails.getLoanId() != null) {
            List<LoanRepaymentScheduleModel> allExisting = loanRepaymentScheduleRepository
                    .findByLoanIdOrderByDueDateAsc(loanDetails.getLoanId());

            List<LoanRepaymentScheduleModel> keptModels = allExisting.stream()
                    .filter(m -> !isNotDueSchedule(m, businessDate))
                    .toList();

            Set<LocalDate> keptDueDates = keptModels.stream()
                    .map(LoanRepaymentScheduleModel::getDueDate)
                    .collect(java.util.stream.Collectors.toSet());

            List<LoanRepaymentScheduleDto> keptDtos = keptModels.stream()
                    .map(model -> {
                        LoanRepaymentScheduleDto dto = modelMapper.map(model, LoanRepaymentScheduleDto.class);
                        dto.setOpeningPrincialBalance(model.getOpeningPrincipalBalance());
                        dto.setOutstandingPrincialBalance(model.getOutstandingPrincipalBalance());
                        dto.setAccuredInterest(model.getInterestAccrued());
                        dto.setCurrency(loanDetails.getCurrency());
                        return dto;
                    })
                    .toList();

            List<LoanRepaymentScheduleDto> newEntries = new ArrayList<>(schedule.stream()
                    .filter(s -> !keptDueDates.contains(s.getDueDate()))
                    .toList());

            if (!newEntries.isEmpty()) {
                BigDecimal accruedFromNotDue = Boolean.TRUE.equals(moveAccrualsToNewSchedule)
                        ? allExisting.stream()
                        .filter(m -> m.getPaymentStatus() == LoanRepaymentStatus.NOT_DUE)
                        .map(m -> m.getInterestAccrued() != null ? m.getInterestAccrued() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        : BigDecimal.ZERO;
                newEntries.get(0).setAccuredInterest(accruedFromNotDue);
            }

            List<LoanRepaymentScheduleDto> combined = new ArrayList<>(keptDtos);
            combined.addAll(newEntries);
            return combined;
        }

        return schedule;

    }

    /**
     * Recalculates future installment amounts for partial liquidation without changing due dates.
     * Uses the existing future schedule rows as the timeline so generated period count always matches.
     */
    public List<LoanRepaymentScheduleDto> generatePartialLiquidationScheduleInPlace(
            LoanModel loanDetails,
            List<LoanRepaymentScheduleModel> futureSchedules
    ) {
        if (futureSchedules == null || futureSchedules.isEmpty()) {
            return List.of();
        }

        validateLoanDetails(loanDetails, true);
        LocalDate businessDate = getAndValidateBusinessDate();
        ProductResponseDto product = getProduct(loanDetails);
        ScheduleGenerationContext scheduleContext =
                ScheduleGenerationContext.fromFutureSchedules(futureSchedules, businessDate);
        BigDecimal loanPrincipal = loanDetails.getPrincipal();

        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {
            return processFixedPayment(loanDetails, businessDate, loanPrincipal, product, scheduleContext);
        }
        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {
            return processReducingBalance(loanDetails, businessDate, loanPrincipal, product, scheduleContext);
        }
        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {
            return processBulletRePayment(loanDetails, businessDate, loanPrincipal, product, scheduleContext);
        }
        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.EQUAL_PRINCIPAL)) {
            return processPrincipalRepayment(loanDetails, businessDate, loanPrincipal, product, scheduleContext);
        }

        throw new BadRequestException(
                "Unsupported repayment pattern for partial liquidation in-place update: "
                        + loanDetails.getRepaymentPattern()
        );
    }

    public Timestamp computeProvisionalMaturityDate(
            LoanDto loanDto,
            LocalDate effectiveStartDate,
            ProductResponseDto product
    ) {
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        String interestComputeType = (String) computeDays.get("computeType");

        LocalDate maturityDate;

        if (Boolean.TRUE.equals(loanDto.getIsSlab())
                && loanDto.getRepaymentDateRange() != null
                && !loanDto.getRepaymentDateRange().isEmpty()) {

            maturityDate = loanDto.getRepaymentDateRange().stream()
                    .map(CustomRepaymentDateRange::getRepaymentDate)
                    .max(LocalDate::compareTo)
                    .orElseThrow(() -> new BadRequestException("Unable to determine maturity date from repayment date range"));

        } else {
            maturityDate = calculateEndDate(
                    effectiveStartDate,
                    loanDto.getTenorValue(),
                    loanDto.getTenorPeriod().name(),
                    interestComputeType
            );
        }

        return Timestamp.valueOf(maturityDate.atStartOfDay());
    }

    private LocalDate getAndValidateBusinessDate() {
        EocDateChangeResponse.Value businessData = camsService.eocDate();
        if (businessData == null || businessData.getDate() == null) {
            throw new BadRequestException("Error retrieving business date");
        }
        return LocalDate.parse(businessData.getDate());
    }

    public List<LoanRepaymentScheduleDto> processFixedPayment(
            LoanModel loanDetails,
            LocalDate startDate,
            BigDecimal loanPrincipal,
            ProductResponseDto product,
            ScheduleGenerationContext context
    ) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = DayCountConvention.ACTUAL_30E.name().equals(interestComputeType);

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getIsSlab() != null && loanDetails.getIsSlab() ? 0 : loanDetails.getCustomTenor()
                : 1;

        List<LocalDate> dueDates;
        List<Integer> effectiveDays;
        int totalPeriods;
        int repaymentPeriods;
        int moratoriumPeriods;
        boolean hasMoratorium;
        boolean isMoratoriumIncludedInLoan;

        if (context.hasFixedDueDates()) {
            dueDates = new ArrayList<>(context.getFixedDueDates());
            effectiveDays = new ArrayList<>(context.getFixedPeriodDays());
            totalPeriods = dueDates.size();
            repaymentPeriods = totalPeriods;
            moratoriumPeriods = 0;
            hasMoratorium = false;
            isMoratoriumIncludedInLoan = false;
        } else {
            int tenor = loanDetails.getTenorValue() +
                    (loanDetails.getIsMoratoriumReq() != null &&
                            loanDetails.getIsMoratoriumReq() &&
                            MoratoriumDuration.NOT_INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration())
                            ? loanDetails.getMoratoriumValue() : 0);
            LocalDate tenorAnchorStartDate = context.getTenorAnchorStartDate(startDate);
            LocalDate endDate = resolveScheduleEndDate(loanDetails, context, tenorAnchorStartDate, tenor);
            int originalTotalPeriods;
            if (loanDetails.getIsSlab() != null && loanDetails.getIsSlab()) {
                List<CustomRepaymentDateRange> repaymentDateRange = loanDetails.getRepaymentDateRange();
                Integer days = Math.toIntExact(ChronoUnit.DAYS.between(startDate, loanDetails.getRepaymentStartDate()));
                CustomRepaymentDateRange repaymentDateRange1 = new CustomRepaymentDateRange();
                repaymentDateRange1.setDaysInTenor(days);
                repaymentDateRange1.setRepaymentDate(loanDetails.getRepaymentStartDate());
                repaymentDateRange.add(0, repaymentDateRange1);
                loanDetails.setRepaymentDateRange(repaymentDateRange);
                originalTotalPeriods = loanDetails.getRepaymentDateRange().size();
            } else if ("CUSTOM".equals(loanDetails.getRepaymentFrequency().name())) {
                originalTotalPeriods = calculateCustomRepaymentPeriods(
                        loanDetails.getTenorPeriod(),
                        interval,
                        loanDetails.getCustomTenorDuration(),
                        loanDetails.getBookingDate(),
                        loanDetails.getRepaymentStartDate(),
                        endDate,
                        interestComputeType
                );
            } else {

                originalTotalPeriods = calculateTotalRepaymentPeriods(
                        loanDetails,
                        tenorAnchorStartDate,
                        endDate,
                        daysInYear,
                        interestComputeType);
            }

            hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
                    && loanDetails.getMoratoriumValue() != null
                    && loanDetails.getMoratoriumPeriod() != null;

            moratoriumPeriods = 0;
            if (hasMoratorium) {
                moratoriumPeriods = convertMoratoriumToRepaymentPeriods(
                        loanDetails.getMoratoriumValue(),
                        loanDetails.getMoratoriumPeriod(),
                        loanDetails.getRepaymentFrequency(),
                        daysInYear
                );
                validateMoratoriumPeriod(loanDetails, daysInYear);
            }
            isMoratoriumIncludedInLoan = hasMoratorium
                    && MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());
            if (isMoratoriumIncludedInLoan) {
                totalPeriods = originalTotalPeriods;
                repaymentPeriods = originalTotalPeriods - moratoriumPeriods;
            } else if (hasMoratorium) {
                totalPeriods = originalTotalPeriods + moratoriumPeriods;
                repaymentPeriods = originalTotalPeriods;
            } else {
                totalPeriods = originalTotalPeriods;
                repaymentPeriods = originalTotalPeriods;
            }
            if (repaymentPeriods <= 0) {
                throw new BadRequestException("Moratorium periods cannot exceed or equal total periods.");
            }

            dueDates = new ArrayList<>(totalPeriods);
            effectiveDays = new ArrayList<>(totalPeriods);
            LocalDate cursor = tenorAnchorStartDate;
            if (loanDetails.getIsSlab() != null && loanDetails.getIsSlab()) {
                List<CustomRepaymentDateRange> predefinedPeriods = loanDetails.getRepaymentDateRange(); // assuming this method exists
                for (CustomRepaymentDateRange period : predefinedPeriods) {
                    dueDates.add(period.getRepaymentDate());
                    effectiveDays.add(period.getDaysInTenor());
                }
            } else {
                for (int i = 0; i < totalPeriods; i++) {
                    LocalDate next;

                    // For modifications, use pre-calculated first due date
                    if (i == 0 && context.isModification()) {
                        next = context.getFirstDueDate();
                    } else {
                        next = calculateDueDate(
                                endDate,
                                cursor,
                                loanDetails.getRepaymentFrequency().name(),
                                1,
                                interval,
                                loanDetails,
                                isActual360
                        );
                    }
                    int days = (int) ChronoUnit.DAYS.between(cursor, next);
                    if (i == 0 && context.isBackdatedStart()) {
                        days = (int) ChronoUnit.DAYS.between(startDate, next);
                    }
                    if (isActual360 && shouldUseFixedActual360Days(loanDetails, cursor, next, interval)) {
                        days = calculateDaysPerRepaymentPeriod(
                                loanDetails.getRepaymentFrequency(),
                                loanDetails.getCustomTenorDuration(),
                                interval
                        );
                    }
                    if (days == 0 && !loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.DAILY)) {
                        continue;
                    }
                    dueDates.add(next);
                    effectiveDays.add(days);
                    cursor = next;
                }

            }

            totalPeriods = dueDates.size();
            repaymentPeriods = totalPeriods - moratoriumPeriods;
        }
        if (repaymentPeriods <= 0) {
            throw new BadRequestException("Moratorium periods cannot exceed or equal generated total periods.");
        }

        MoratoriumTypeEnum moratoriumType = hasMoratorium && loanDetails.getMoratoriumType() != null
                ? loanDetails.getMoratoriumType()
                : MoratoriumTypeEnum.Principal_and_interest;
        boolean isPrincipalOnlyMoratorium = MoratoriumTypeEnum.Principal_only.equals(moratoriumType);
        boolean isInterestOnlyMoratorium = MoratoriumTypeEnum.Interest_only.equals(moratoriumType);
        int principalRepaymentPeriods = isInterestOnlyMoratorium ? totalPeriods : repaymentPeriods;

        List<Boolean> skip = new ArrayList<>(Collections.nCopies(totalPeriods, false));
        for (int i = 0; i < moratoriumPeriods; i++) skip.set(i, true);


        BigDecimal fixedPrincipalPayment = loanPrincipal
                .divide(BigDecimal.valueOf(principalRepaymentPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        BigDecimal totalMorInterest = BigDecimal.ZERO;
        if (hasMoratorium
                && !isPrincipalOnlyMoratorium
                && (isMoratoriumIncludedInLoan || isInterestOnlyMoratorium)) {
            for (int i = 0; i < moratoriumPeriods; i++) {
                totalMorInterest = totalMorInterest.add(calculatePeriodInterest(
                        loanPrincipal, loanDetails.getInterestRate(), interestComputeType, product,
                        startDate, dueDates, effectiveDays, i, isActual360, loanDetails));
            }
        }

        int deferredInterestPeriods = (int) skip.stream().filter(Boolean.FALSE::equals).count();
        BigDecimal deferredPerPeriod = BigDecimal.ZERO;
        if (totalMorInterest.compareTo(BigDecimal.ZERO) > 0 && deferredInterestPeriods > 0) {
            deferredPerPeriod = totalMorInterest.divide(BigDecimal.valueOf(deferredInterestPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        }

        BigDecimal outstandingBalance = loanPrincipal;
        BigDecimal amortizationBalance = loanPrincipal;
        BigDecimal totalPrincipalPaid = BigDecimal.ZERO;

        int grace = getGracePeriodInDays(product);

        for (int i = 0; i < effectiveDays.size(); i++) {
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), grace);
            LocalDate scheduleStartDate = resolveScheduleStartDate(context, startDate, dueDates, i);
            dto.setScheduleStartDate(scheduleStartDate);
            int days = effectiveDays.get(i);
            if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumPeriod().equals("MONTHS")) {
                days = isActual360 ? DAYS_IN_MONTH : effectiveDays.get(i);
            }
            dto.setPeriodsInDay(days);

            //scheduleStartDate. is know
            // schdule endate is know
//            BigDecimal dayFrac = BigDecimal.valueOf(days)
//                    .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
            if (skip.get(i)) {
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                BigDecimal interestThis = calculatePeriodInterest(
                        loanPrincipal, loanDetails.getInterestRate(), interestComputeType, product,
                        startDate, dueDates, effectiveDays, i, isActual360, loanDetails);
                switch (moratoriumType) {
                    case Interest_only -> {
                        BigDecimal finalPrincipal = fixedPrincipalPayment;
                        if (i == totalPeriods - 1) {
                            finalPrincipal = loanPrincipal.subtract(totalPrincipalPaid);
                        }

                        dto.setInterest(roundBigDecimalAmount(interestThis));
                        dto.setPrincipal(roundBigDecimalAmount(finalPrincipal));
                        dto.setTotalAmount(roundBigDecimalAmount(finalPrincipal));
                        dto.setDeferredInterest(BigDecimal.ZERO);
                        dto.setTotalOutstandingBalance(roundBigDecimalAmount(finalPrincipal));

                        outstandingBalance = outstandingBalance.add(interestThis).subtract(finalPrincipal);
                        amortizationBalance = amortizationBalance.subtract(finalPrincipal);
                        totalPrincipalPaid = totalPrincipalPaid.add(finalPrincipal);
                        dto.setOutstandingPrincialBalance(i == totalPeriods - 1 ? BigDecimal.ZERO : roundBigDecimalAmount(amortizationBalance));
                        loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                    }
                    case Principal_only -> {
                        dto.setInterest(roundBigDecimalAmount(interestThis));
                        dto.setPrincipal(BigDecimal.ZERO);
                        dto.setTotalAmount(roundBigDecimalAmount(interestThis));
                        dto.setDeferredInterest(BigDecimal.ZERO);
                        dto.setTotalOutstandingBalance(BigDecimal.ZERO);
                        dto.setOutstandingPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                        loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                    }
                    case Principal_and_interest -> {
                        if (isMoratoriumIncludedInLoan) {
                            dto.setInterest(roundBigDecimalAmount(interestThis));
                        } else {
                            dto.setInterest(BigDecimal.ZERO);
                        }
                        dto.setPrincipal(BigDecimal.ZERO);
                        dto.setTotalAmount(BigDecimal.ZERO);
                        dto.setDeferredInterest(BigDecimal.ZERO);
                        dto.setPaymentStatus(LoanRepaymentStatus.PAYMENT_HOLIDAY);
                        dto.setLoanStatus(LoanRepaymentStatus.PAYMENT_HOLIDAY);

                        outstandingBalance = outstandingBalance.add(interestThis);
                        dto.setOutstandingPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                        loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                    }
                }
            } else {
                dto.setDeferredInterest(roundBigDecimalAmount(deferredPerPeriod));
                BigDecimal interestThis = calculatePeriodInterest(
                        loanPrincipal, loanDetails.getInterestRate(), interestComputeType, product,
                        startDate, dueDates, effectiveDays, i, isActual360, loanDetails);
                BigDecimal finalPrincipal = fixedPrincipalPayment;
                if (i == totalPeriods - 1) {
                    finalPrincipal = loanPrincipal.subtract(totalPrincipalPaid);
                }

                BigDecimal totalPay = finalPrincipal.add(interestThis);
                BigDecimal finalTotalPayment = totalPay.add(deferredPerPeriod);

                dto.setOpeningPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                dto.setInterest(roundBigDecimalAmount(interestThis));
                dto.setPrincipal(roundBigDecimalAmount(finalPrincipal));
                dto.setTotalAmount(roundBigDecimalAmount(finalTotalPayment));
                dto.setTotalOutstandingBalance(roundBigDecimalAmount(finalPrincipal));
                outstandingBalance = outstandingBalance.subtract(finalPrincipal);
                amortizationBalance = amortizationBalance.subtract(finalPrincipal);
                totalPrincipalPaid = totalPrincipalPaid.add(finalPrincipal);

                dto.setOutstandingPrincialBalance(i == totalPeriods - 1 ? BigDecimal.ZERO : roundBigDecimalAmount(amortizationBalance));
            }
            schedule.add(dto);
        }
        return schedule;
    }


    private BigDecimal calculateTenorInYears(int tenorValue, String tenorPeriod, int daysInYear, LocalDate startDate, LocalDate endDate) {
        BigDecimal tenorInDays = switch (tenorPeriod.toUpperCase()) {
            case "DAYS" -> BigDecimal.valueOf(ChronoUnit.DAYS.between(startDate, endDate));
            case "WEEKS" -> BigDecimal.valueOf(tenorValue * 7);
            case "MONTHS" -> BigDecimal.valueOf(tenorValue * 30);
            case "QUARTERS" -> BigDecimal.valueOf(tenorValue * 90);
            case "BI_ANNUALLY" -> BigDecimal.valueOf(tenorValue * 180);
            case "YEARS" -> BigDecimal.valueOf(tenorValue * daysInYear);
            default -> throw new IllegalArgumentException("Invalid tenor period: " + tenorPeriod);
        };

        return tenorInDays.divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
    }

    public List<LoanRepaymentScheduleDto> processReducingBalance(
            LoanModel loanDetails,
            LocalDate startDate,
            BigDecimal loanPrincipal,
            ProductResponseDto product,
            ScheduleGenerationContext context
    ) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = DayCountConvention.ACTUAL_30E.name().equals(interestComputeType);

        BigDecimal ratePerAnnum =
                loanDetails.getInterestRate().compareTo(BigDecimal.ZERO) <= 0
                        ? BigDecimal.ZERO
                        : loanDetails.getInterestRate()
                        .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getIsSlab() != null && loanDetails.getIsSlab() ? 0 : loanDetails.getCustomTenor()
                : 1;

        List<LocalDate> dueDates;
        List<Integer> effectiveDays;
        int totalPeriods;
        int repaymentPeriods;
        int moratoriumPeriods;
        boolean hasMoratorium;
        boolean isMoratoriumIncludedInLoan;

        if (context.hasFixedDueDates()) {
            dueDates = new ArrayList<>(context.getFixedDueDates());
            effectiveDays = new ArrayList<>(context.getFixedPeriodDays());
            totalPeriods = dueDates.size();
            repaymentPeriods = totalPeriods;
            moratoriumPeriods = 0;
            hasMoratorium = false;
            isMoratoriumIncludedInLoan = false;
        } else {
            int tenor = loanDetails.getTenorValue() +
                    (loanDetails.getIsMoratoriumReq() != null &&
                            loanDetails.getIsMoratoriumReq() &&
                            MoratoriumDuration.NOT_INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration())
                            ? loanDetails.getMoratoriumValue() : 0);
            LocalDate tenorAnchorStartDate = context.getTenorAnchorStartDate(startDate);
            LocalDate endDate = resolveScheduleEndDate(loanDetails, context, tenorAnchorStartDate, tenor);
            int originalTotalPeriods;
            if (loanDetails.getIsSlab() != null && loanDetails.getIsSlab()) {
                originalTotalPeriods = loanDetails.getRepaymentDateRange().size();
            } else if ("CUSTOM".equals(loanDetails.getRepaymentFrequency().name())) {
                originalTotalPeriods = calculateCustomRepaymentPeriods(
                        loanDetails.getTenorPeriod(),
                        interval,
                        loanDetails.getCustomTenorDuration(),
                        loanDetails.getBookingDate(),
                        loanDetails.getRepaymentStartDate(),
                        endDate,
                        interestComputeType
                );
            } else {
                originalTotalPeriods = calculateTotalRepaymentPeriods(
                        loanDetails,
                        tenorAnchorStartDate,
                        endDate,
                        daysInYear,
                        interestComputeType);
            }

            hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
                    && loanDetails.getMoratoriumValue() != null
                    && loanDetails.getMoratoriumPeriod() != null;
            moratoriumPeriods = 0;
            if (hasMoratorium) {
                moratoriumPeriods = convertMoratoriumToRepaymentPeriods(
                        loanDetails.getMoratoriumValue(),
                        loanDetails.getMoratoriumPeriod(),
                        loanDetails.getRepaymentFrequency(),
                        daysInYear
                );
                validateMoratoriumPeriod(loanDetails, daysInYear);
            }
            isMoratoriumIncludedInLoan = hasMoratorium
                    && MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());

            if (isMoratoriumIncludedInLoan) {
                totalPeriods = originalTotalPeriods;
                repaymentPeriods = originalTotalPeriods - moratoriumPeriods;
            } else if (hasMoratorium) {
                totalPeriods = originalTotalPeriods + moratoriumPeriods;
                repaymentPeriods = originalTotalPeriods;
            } else {
                totalPeriods = originalTotalPeriods;
                repaymentPeriods = originalTotalPeriods;
            }
            if (repaymentPeriods <= 0) {
                throw new IllegalArgumentException("Moratorium periods cannot exceed or equal total periods.");
            }

            dueDates = new ArrayList<>(totalPeriods);
            effectiveDays = new ArrayList<>(totalPeriods);
            LocalDate cursor = tenorAnchorStartDate;
            if (loanDetails.getIsSlab() != null && loanDetails.getIsSlab()) {
                List<CustomRepaymentDateRange> predefinedPeriods = loanDetails.getRepaymentDateRange(); // assuming this method exists
                for (CustomRepaymentDateRange period : predefinedPeriods) {
                    dueDates.add(period.getRepaymentDate());
                    effectiveDays.add(period.getDaysInTenor());
                }
            } else {
                for (int i = 0; i < totalPeriods; i++) {
                    LocalDate next;

                    // For modifications, use pre-calculated first due date
                    if (i == 0 && context.isModification()) {
                        next = context.getFirstDueDate();
                    } else {
                        next = calculateDueDate(
                                endDate,
                                cursor,
                                loanDetails.getRepaymentFrequency().name(),
                                1,
                                interval,
                                loanDetails,
                                isActual360
                        );
                    }
                    int days = (int) ChronoUnit.DAYS.between(cursor, next);
                    if (i == 0 && context.isBackdatedStart()) {
                        days = (int) ChronoUnit.DAYS.between(startDate, next);
                    }
                    if (isActual360 && shouldUseFixedActual360Days(loanDetails, cursor, next, interval)) {
                        days = calculateDaysPerRepaymentPeriod(
                                loanDetails.getRepaymentFrequency(),
                                loanDetails.getCustomTenorDuration(),
                                interval
                        );
                    }
                    if (days == 0 && !loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.DAILY)) {
                        continue;
                    }
                    dueDates.add(next);
                    effectiveDays.add(days);
                    cursor = next;
                }
            }

            totalPeriods = dueDates.size();
            repaymentPeriods = totalPeriods - moratoriumPeriods;
        }
        if (repaymentPeriods <= 0) {
            throw new IllegalArgumentException("Moratorium periods cannot exceed or equal generated total periods.");
        }

        MoratoriumTypeEnum moratoriumType = hasMoratorium && loanDetails.getMoratoriumType() != null
                ? loanDetails.getMoratoriumType()
                : MoratoriumTypeEnum.Principal_and_interest;
        boolean isPrincipalOnlyMoratorium = MoratoriumTypeEnum.Principal_only.equals(moratoriumType);
        boolean isInterestOnlyMoratorium = MoratoriumTypeEnum.Interest_only.equals(moratoriumType);
        int amortizationPeriods = isInterestOnlyMoratorium ? totalPeriods : repaymentPeriods;

        // Mark skips
        List<Boolean> skip = new ArrayList<>(Collections.nCopies(totalPeriods, false));
        for (int i = 0; i < moratoriumPeriods; i++) skip.set(i, true);

        int freqPerYear = calculateFrequencyPerYear(
                loanDetails.getRepaymentFrequency(),
                loanDetails.getCustomTenorDuration(),
                interval,
                daysInYear
        );

        BigDecimal ratePerPeriod = ratePerAnnum
                .divide(BigDecimal.valueOf(freqPerYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

        BigDecimal emi = BigDecimal.ZERO;
        BigDecimal onePlusRate = BigDecimal.ONE.add(ratePerPeriod);
        BigDecimal onePlusRatePowerN = onePlusRate.pow(amortizationPeriods);

        if (ratePerPeriod.compareTo(BigDecimal.ZERO) == 0) {
            emi = loanPrincipal.divide(BigDecimal.valueOf(amortizationPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        } else {
            emi = loanPrincipal
                    .multiply(ratePerPeriod)
                    .multiply(onePlusRatePowerN)
                    .divide(onePlusRatePowerN.subtract(BigDecimal.ONE), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        }

        BigDecimal outstandingBalance = loanPrincipal;
        BigDecimal amortizationBalance = loanPrincipal;

        BigDecimal totalMorInterest = BigDecimal.ZERO;
        if (hasMoratorium
                && !isPrincipalOnlyMoratorium
                && (isMoratoriumIncludedInLoan || isInterestOnlyMoratorium)) {
            BigDecimal tempBalance = loanPrincipal;
            for (int i = 0; i < moratoriumPeriods; i++) {
                BigDecimal periodInterest = calculatePeriodInterest(
                        tempBalance, loanDetails.getInterestRate(), interestComputeType, product,
                        startDate, dueDates, effectiveDays, i, isActual360, loanDetails);
                totalMorInterest = totalMorInterest.add(periodInterest);
                if (isInterestOnlyMoratorium) {
                    BigDecimal principalThis = emi.subtract(periodInterest);
                    if (principalThis.compareTo(tempBalance) > 0) principalThis = tempBalance;
                    tempBalance = tempBalance.subtract(principalThis);
                }
            }
        }
        int deferredInterestPeriods = (int) skip.stream().filter(Boolean.FALSE::equals).count();
        BigDecimal deferredPerPeriod = BigDecimal.ZERO;
        if (totalMorInterest.compareTo(BigDecimal.ZERO) > 0 && deferredInterestPeriods > 0) {
            deferredPerPeriod = totalMorInterest.divide(BigDecimal.valueOf(deferredInterestPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        }

        int grace = getGracePeriodInDays(product);

        // Build schedule
        for (int i = 0; i < effectiveDays.size(); i++) {
            LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), grace);

            LocalDate scheduleStartDate = resolveScheduleStartDate(context, startDate, dueDates, i);

            dto.setScheduleStartDate(scheduleStartDate);
            int days = effectiveDays.get(i);
            if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumPeriod().equals("MONTHS")) {
                days = isActual360 ? DAYS_IN_MONTH : effectiveDays.get(i);
            }
            dto.setPeriodsInDay(days);
//            BigDecimal dayFrac = BigDecimal.valueOf(days)
//                    .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
            if (skip.get(i)) {
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                BigDecimal interestThis = calculatePeriodInterest(
                        amortizationBalance, loanDetails.getInterestRate(), interestComputeType, product,
                        startDate, dueDates, effectiveDays, i, isActual360, loanDetails);
                switch (moratoriumType) {
                    case Interest_only -> {
                        BigDecimal finalPrincipal = emi.subtract(interestThis);
                        if (finalPrincipal.compareTo(amortizationBalance) > 0) {
                            finalPrincipal = amortizationBalance;
                        }
                        if (i == totalPeriods - 1 || finalPrincipal.compareTo(amortizationBalance) > 0) {
                            finalPrincipal = amortizationBalance;
                        }

                        dto.setInterest(roundBigDecimalAmount(interestThis));
                        dto.setPrincipal(roundBigDecimalAmount(finalPrincipal));
                        dto.setTotalAmount(roundBigDecimalAmount(finalPrincipal));
                        dto.setDeferredInterest(BigDecimal.ZERO);
                        dto.setTotalOutstandingBalance(roundBigDecimalAmount(finalPrincipal));

                        outstandingBalance = outstandingBalance.add(interestThis).subtract(finalPrincipal);
                        amortizationBalance = amortizationBalance.subtract(finalPrincipal);
                        dto.setOutstandingPrincialBalance(i == totalPeriods - 1 ? BigDecimal.ZERO : roundBigDecimalAmount(amortizationBalance));
                        loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                    }
                    case Principal_only -> {
                        dto.setInterest(roundBigDecimalAmount(interestThis));
                        dto.setPrincipal(BigDecimal.ZERO);
                        dto.setTotalAmount(roundBigDecimalAmount(interestThis));
                        dto.setDeferredInterest(BigDecimal.ZERO);
                        dto.setTotalOutstandingBalance(BigDecimal.ZERO);
                        dto.setOutstandingPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                        loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                    }
                    case Principal_and_interest, None -> {
                        if (isMoratoriumIncludedInLoan) {
                            dto.setInterest(roundBigDecimalAmount(interestThis));
                        } else {
                            dto.setInterest(BigDecimal.ZERO);
                        }
                        dto.setPrincipal(BigDecimal.ZERO);
                        dto.setTotalAmount(BigDecimal.ZERO); // No payment during moratorium
                        dto.setDeferredInterest(BigDecimal.ZERO);
                        dto.setPaymentStatus(LoanRepaymentStatus.PAYMENT_HOLIDAY);
                        dto.setLoanStatus(LoanRepaymentStatus.PAYMENT_HOLIDAY);
                        outstandingBalance = outstandingBalance.add(interestThis);
                        dto.setOutstandingPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                        loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                    }
                }
            } else {
                dto.setDeferredInterest(roundBigDecimalAmount(deferredPerPeriod));
                BigDecimal interestThis = calculatePeriodInterest(
                        amortizationBalance, loanDetails.getInterestRate(), interestComputeType, product,
                        startDate, dueDates, effectiveDays, i, isActual360, loanDetails);

                BigDecimal finalPrincipal = emi.subtract(interestThis);

                if (finalPrincipal.compareTo(amortizationBalance) > 0) {
                    finalPrincipal = amortizationBalance;
                }
                if (i == totalPeriods - 1 || finalPrincipal.compareTo(amortizationBalance) > 0) {
                    finalPrincipal = amortizationBalance;
                }

                BigDecimal totalPay = finalPrincipal.add(interestThis);
                BigDecimal finalTotalPayment = totalPay.add(deferredPerPeriod);
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                dto.setInterest(roundBigDecimalAmount(interestThis));
                dto.setPrincipal(roundBigDecimalAmount(finalPrincipal));
                dto.setTotalAmount(roundBigDecimalAmount(finalTotalPayment));
                dto.setTotalOutstandingBalance(roundBigDecimalAmount(finalPrincipal));
                outstandingBalance = outstandingBalance.subtract(finalPrincipal);
                amortizationBalance = amortizationBalance.subtract(finalPrincipal);
                dto.setOutstandingPrincialBalance(i == totalPeriods - 1 ? BigDecimal.ZERO : roundBigDecimalAmount(amortizationBalance));
            }
            schedule.add(dto);
        }
        return schedule;
    }


    public List<LoanRepaymentScheduleDto> processPrincipalRepayment(
            LoanModel loanDetails,
            LocalDate startDate,
            BigDecimal loanPrincipal,
            ProductResponseDto product,
            ScheduleGenerationContext context
    ) {
        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        boolean isActual360 = DayCountConvention.ACTUAL_30E.name().equals(interestComputeType);
        int interval = "CUSTOM".equals(loanDetails.getRepaymentFrequency().name())
                ? loanDetails.getIsSlab() != null && loanDetails.getIsSlab() ? 0 : loanDetails.getCustomTenor()
                : 1;

        List<LocalDate> dueDates;
        List<Integer> effectiveDays;
        int totalPeriods;
        int repaymentPeriods;
        int moratoriumPeriods;
        boolean hasMoratorium;
        boolean isMoratoriumIncludedInLoan;

        if (context.hasFixedDueDates()) {
            dueDates = new ArrayList<>(context.getFixedDueDates());
            effectiveDays = new ArrayList<>(context.getFixedPeriodDays());
            totalPeriods = dueDates.size();
            repaymentPeriods = totalPeriods;
            moratoriumPeriods = 0;
            hasMoratorium = false;
            isMoratoriumIncludedInLoan = false;
        } else {
            int tenor = loanDetails.getTenorValue() +
                    (loanDetails.getIsMoratoriumReq() != null &&
                            loanDetails.getIsMoratoriumReq() &&
                            MoratoriumDuration.NOT_INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration())
                            ? loanDetails.getMoratoriumValue() : 0);

            LocalDate tenorAnchorStartDate = context.getTenorAnchorStartDate(startDate);
            LocalDate endDate = resolveScheduleEndDate(loanDetails, context, tenorAnchorStartDate, tenor);
            int originalTotalPeriods = 0;
            if (loanDetails.getIsSlab() != null && loanDetails.getIsSlab()) {
                List<CustomRepaymentDateRange> repaymentDateRange = loanDetails.getRepaymentDateRange();
                Integer days = Math.toIntExact(ChronoUnit.DAYS.between(startDate, loanDetails.getRepaymentStartDate()));
                CustomRepaymentDateRange repaymentDateRange1 = new CustomRepaymentDateRange();
                repaymentDateRange1.setDaysInTenor(days);
                repaymentDateRange1.setRepaymentDate(loanDetails.getRepaymentStartDate());
                repaymentDateRange.add(0, repaymentDateRange1);
                loanDetails.setRepaymentDateRange(repaymentDateRange);
                originalTotalPeriods = loanDetails.getRepaymentDateRange().size();
            } else if ("CUSTOM".equals(loanDetails.getRepaymentFrequency().name())) {
                originalTotalPeriods = calculateCustomRepaymentPeriods(
                        loanDetails.getTenorPeriod(),
                        interval,
                        loanDetails.getCustomTenorDuration(),
                        loanDetails.getBookingDate(),
                        loanDetails.getRepaymentStartDate(),
                        endDate,
                        interestComputeType
                );
            } else {
                originalTotalPeriods = calculateTotalRepaymentPeriods(
                        loanDetails,
                        tenorAnchorStartDate,
                        endDate,
                        daysInYear,
                        interestComputeType);
            }

            hasMoratorium = Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
                    && loanDetails.getMoratoriumValue() != null
                    && loanDetails.getMoratoriumPeriod() != null;
            moratoriumPeriods = 0;
            if (hasMoratorium) {
                moratoriumPeriods = convertMoratoriumToRepaymentPeriods(
                        loanDetails.getMoratoriumValue(),
                        loanDetails.getMoratoriumPeriod(),
                        loanDetails.getRepaymentFrequency(),
                        daysInYear
                );
                validateMoratoriumPeriod(loanDetails, daysInYear);
            }
            isMoratoriumIncludedInLoan = hasMoratorium
                    && MoratoriumDuration.INCLUDED_IN_LOAN.equals(loanDetails.getMoratoriumDuration());
            if (isMoratoriumIncludedInLoan) {
                totalPeriods = originalTotalPeriods;
                repaymentPeriods = originalTotalPeriods - moratoriumPeriods;
            } else if (hasMoratorium) {
                totalPeriods = originalTotalPeriods + moratoriumPeriods;
                repaymentPeriods = originalTotalPeriods;
            } else {
                totalPeriods = originalTotalPeriods;
                repaymentPeriods = originalTotalPeriods;
            }
            if (repaymentPeriods <= 0) {
                throw new IllegalArgumentException("Moratorium periods cannot exceed or equal total periods.");
            }

            dueDates = new ArrayList<>(totalPeriods);
            effectiveDays = new ArrayList<>(totalPeriods);
            LocalDate cursor = tenorAnchorStartDate;

            if (loanDetails.getIsSlab() != null && loanDetails.getIsSlab()) {
                List<CustomRepaymentDateRange> predefinedPeriods = loanDetails.getRepaymentDateRange(); // assuming this method exists
                for (CustomRepaymentDateRange period : predefinedPeriods) {
                    dueDates.add(period.getRepaymentDate());
                    effectiveDays.add(period.getDaysInTenor());
                }
            } else {
                for (int i = 0; i < totalPeriods; i++) {
                    LocalDate next;

                    // For modifications, use pre-calculated first due date
                    if (i == 0 && context.isModification()) {
                        next = context.getFirstDueDate();
                    } else {
                        next = calculateDueDate(
                                endDate,
                                cursor,
                                loanDetails.getRepaymentFrequency().name(),
                                1,
                                interval,
                                loanDetails,
                                isActual360
                        );
                    }
                    int days = (int) ChronoUnit.DAYS.between(cursor, next);
                    if (i == 0 && context.isBackdatedStart()) {
                        days = (int) ChronoUnit.DAYS.between(startDate, next);
                    }
                    if (isActual360 && shouldUseFixedActual360Days(loanDetails, cursor, next, interval)) {
                        days = calculateDaysPerRepaymentPeriod(
                                loanDetails.getRepaymentFrequency(),
                                loanDetails.getCustomTenorDuration(),  // customUnit
                                interval
                        );
                    }
                    if (days == 0 && !loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.DAILY)) {
                        continue;
                    }
                    dueDates.add(next);
                    effectiveDays.add(days);
                    cursor = next;
                }
            }

            totalPeriods = dueDates.size();
            repaymentPeriods = totalPeriods - moratoriumPeriods;
        }
        if (repaymentPeriods <= 0) {
            throw new IllegalArgumentException("Moratorium periods cannot exceed or equal generated total periods.");
        }

        MoratoriumTypeEnum moratoriumType = hasMoratorium && loanDetails.getMoratoriumType() != null
                ? loanDetails.getMoratoriumType()
                : MoratoriumTypeEnum.Principal_and_interest;
        boolean isPrincipalOnlyMoratorium = MoratoriumTypeEnum.Principal_only.equals(moratoriumType);
        boolean isInterestOnlyMoratorium = MoratoriumTypeEnum.Interest_only.equals(moratoriumType);
        int principalRepaymentPeriods = isInterestOnlyMoratorium ? totalPeriods : totalPeriods - moratoriumPeriods;

        List<Boolean> skip = new ArrayList<>(Collections.nCopies(totalPeriods, false));
        for (int i = 0; i < moratoriumPeriods; i++) skip.set(i, true);

//        int freqPerYear = calculateFrequencyPerYear(
//                loanDetails.getRepaymentFrequency(),
//                loanDetails.getCustomTenorDuration(),
//                interval,
//                daysInYear
//        );
//        BigDecimal ratePerPeriod = ratePerAnnum
//                .divide(BigDecimal.valueOf(freqPerYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        BigDecimal emi;
        if (hasMoratorium) {
            int remainingTenor = principalRepaymentPeriods;
            emi = loanPrincipal
                    .divide(BigDecimal.valueOf(remainingTenor), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        } else {
            emi = loanPrincipal
                    .divide(BigDecimal.valueOf(totalPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        }

        BigDecimal outstandingBalance = loanPrincipal;
        BigDecimal amortizationBalance = loanPrincipal;

        BigDecimal totalMorInterest = BigDecimal.ZERO;
        if (hasMoratorium
                && !isPrincipalOnlyMoratorium
                && (isMoratoriumIncludedInLoan || isInterestOnlyMoratorium)) {
            BigDecimal tempBalance = loanPrincipal;
            for (int i = 0; i < moratoriumPeriods; i++) {
                BigDecimal periodInterest = calculatePeriodInterest(
                        tempBalance, loanDetails.getInterestRate(), interestComputeType, product,
                        startDate, dueDates, effectiveDays, i, isActual360, loanDetails);
                totalMorInterest = totalMorInterest.add(periodInterest);
                if (isInterestOnlyMoratorium) {
                    BigDecimal principalThis = emi;
                    if (principalThis.compareTo(tempBalance) > 0) principalThis = tempBalance;
                    tempBalance = tempBalance.subtract(principalThis);
                }
            }
        }
        int deferredInterestPeriods = (int) skip.stream().filter(Boolean.FALSE::equals).count();
        BigDecimal deferredPerPeriod = BigDecimal.ZERO;
        if (totalMorInterest.compareTo(BigDecimal.ZERO) > 0 && deferredInterestPeriods > 0) {
            deferredPerPeriod = totalMorInterest.divide(BigDecimal.valueOf(deferredInterestPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        }

        int grace = getGracePeriodInDays(product);

        try {
            for (int i = 0; i < effectiveDays.size(); i++) {
                LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, dueDates.get(i), grace);
                LocalDate scheduleStartDate = resolveScheduleStartDate(context, startDate, dueDates, i);
                dto.setScheduleStartDate(scheduleStartDate);
                int days = effectiveDays.get(i);
                if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumPeriod().equals("MONTHS")) {
                    days = isActual360 ? DAYS_IN_MONTH : effectiveDays.get(i);
                }
                dto.setPeriodsInDay(days);

//            BigDecimal dayFrac = BigDecimal.valueOf(days)
//                    .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

                if (skip.get(i)) {
                    dto.setOpeningPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                    BigDecimal interestThis = calculatePeriodInterest(
                            amortizationBalance, loanDetails.getInterestRate(), interestComputeType, product,
                            startDate, dueDates, effectiveDays, i, isActual360, loanDetails);
                    switch (moratoriumType) {
                        case Interest_only -> {
                            BigDecimal principalThis = emi;

                            if (principalThis.compareTo(amortizationBalance) > 0) {
                                principalThis = amortizationBalance;
                            }
                            if (i == totalPeriods - 1 || principalThis.compareTo(amortizationBalance) > 0) {
                                principalThis = amortizationBalance;
                            }

                            dto.setInterest(roundBigDecimalAmount(interestThis));
                            dto.setPrincipal(roundBigDecimalAmount(principalThis));
                            dto.setTotalAmount(roundBigDecimalAmount(principalThis));
                            dto.setDeferredInterest(BigDecimal.ZERO);
                            dto.setTotalOutstandingBalance(roundBigDecimalAmount(principalThis));

                            outstandingBalance = outstandingBalance.add(interestThis).subtract(principalThis);
                            amortizationBalance = amortizationBalance.subtract(principalThis);
                            dto.setOutstandingPrincialBalance(i == totalPeriods - 1 ? BigDecimal.ZERO : roundBigDecimalAmount(amortizationBalance));
                            loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                        }
                        case Principal_only -> {
                            dto.setInterest(roundBigDecimalAmount(interestThis));
                            dto.setPrincipal(BigDecimal.ZERO);
                            dto.setTotalAmount(roundBigDecimalAmount(interestThis));
                            dto.setDeferredInterest(BigDecimal.ZERO);
                            dto.setTotalOutstandingBalance(BigDecimal.ZERO);
                            dto.setOutstandingPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                            loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                        }
                        case Principal_and_interest -> {
                            if (isMoratoriumIncludedInLoan) {
                                dto.setInterest(roundBigDecimalAmount(interestThis));
                            } else {
                                dto.setInterest(BigDecimal.ZERO);
                            }
                            dto.setPrincipal(BigDecimal.ZERO);
                            dto.setTotalAmount(BigDecimal.ZERO); // No payment during moratorium
                            dto.setDeferredInterest(BigDecimal.ZERO);
                            dto.setPaymentStatus(LoanRepaymentStatus.PAYMENT_HOLIDAY);
                            dto.setLoanStatus(LoanRepaymentStatus.PAYMENT_HOLIDAY);
                            outstandingBalance = outstandingBalance.add(interestThis);
                            dto.setOutstandingPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                            loanDetails.setMoratoriumExpiryDate(dto.getDueDate());
                        }
                    }
                } else {
                    dto.setDeferredInterest(roundBigDecimalAmount(deferredPerPeriod));
                    BigDecimal interestThis = calculatePeriodInterest(
                            amortizationBalance, loanDetails.getInterestRate(), interestComputeType, product,
                            startDate, dueDates, effectiveDays, i, isActual360, loanDetails);

                    BigDecimal principalThis = emi;

                    if (principalThis.compareTo(amortizationBalance) > 0) {
                        principalThis = amortizationBalance;
                    }
                    if (i == totalPeriods - 1 || principalThis.compareTo(amortizationBalance) > 0) {
                        principalThis = amortizationBalance;
                    }

                    BigDecimal totalPay = principalThis.add(interestThis);

                    BigDecimal finalTotalPayment = totalPay.add(deferredPerPeriod);

                    dto.setOpeningPrincialBalance(roundBigDecimalAmount(amortizationBalance));
                    dto.setInterest(roundBigDecimalAmount(interestThis));
                    dto.setPrincipal(roundBigDecimalAmount(principalThis));
                    dto.setTotalAmount(roundBigDecimalAmount(finalTotalPayment));
                    dto.setTotalOutstandingBalance(roundBigDecimalAmount(principalThis));
                    outstandingBalance = outstandingBalance.subtract(principalThis);
                    amortizationBalance = amortizationBalance.subtract(principalThis);
                    dto.setOutstandingPrincialBalance(i == totalPeriods - 1 ? BigDecimal.ZERO : roundBigDecimalAmount(amortizationBalance));
                }
                schedule.add(dto);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return schedule;
    }


    public static int calculateFrequencyPerYear(
            LoanRepaymentFrequency frequency,
            LoanCustomTenorPeriod customUnit,
            int customInterval,
            int daysInYear
    ) {
        return switch (frequency) {
            case DAILY -> daysInYear;
            case WEEKLY -> 52;
            case MONTHLY -> 12;
            case QUARTERLY -> 4;
            case BI_ANNUALLY -> 2;
            case ANNUALLY -> 1;
            case CUSTOM -> {
                if (customInterval <= 0) {
                    throw new IllegalArgumentException("Custom interval must be greater than 0");
                }

                int freq = switch (customUnit) {
                    case DAYS -> daysInYear / customInterval;
                    case WEEKS -> 52 / customInterval;
                    case MONTHS -> 12 / customInterval;
                    case QUARTERS -> 4 / customInterval;
                    case YEARS -> 1 / customInterval;
                };

                if (freq < 1) {
                    throw new IllegalArgumentException("Custom interval is too large for annual frequency");
                }

                yield freq;
            }
            default -> throw new IllegalArgumentException("Unsupported repayment frequency: " + frequency);
        };
    }

    private boolean shouldUseFixedActual360Days(
            LoanModel loanDetails,
            LocalDate periodStart,
            LocalDate periodEnd,
            int interval
    ) {
        LoanRepaymentFrequency frequency = loanDetails.getRepaymentFrequency();
        LoanCustomTenorPeriod customUnit = loanDetails.getCustomTenorDuration();

        boolean isMonthBasedPeriod = switch (frequency) {
            case MONTHLY, QUARTERLY, BI_ANNUALLY, ANNUALLY -> true;
            case CUSTOM -> customUnit == LoanCustomTenorPeriod.MONTHS
                    || customUnit == LoanCustomTenorPeriod.QUARTERS
                    || customUnit == LoanCustomTenorPeriod.YEARS;
            default -> false;
        };

        if (!isMonthBasedPeriod) {
            return false;
        }

        LocalDate nominalEnd = switch (frequency) {
            case MONTHLY -> periodStart.plusMonths(1);
            case QUARTERLY -> periodStart.plusMonths(3);
            case BI_ANNUALLY -> periodStart.plusMonths(6);
            case ANNUALLY -> periodStart.plusYears(1);
            case CUSTOM -> switch (customUnit) {
                case MONTHS -> periodStart.plusMonths(interval);
                case QUARTERS -> periodStart.plusMonths(interval * 3L);
                case YEARS -> periodStart.plusYears(interval);
                default -> periodEnd;
            };
            default -> periodEnd;
        };

        // If the schedule end is truncated before the nominal period end, use exact day count.
        return !periodEnd.isBefore(nominalEnd);
    }


    public static int calculateDaysPerRepaymentPeriod(
            LoanRepaymentFrequency frequency,
            LoanCustomTenorPeriod customUnit,
            int interval
    ) {

        return switch (frequency) {
            case DAILY -> 1;
            case WEEKLY -> 7;
            case MONTHLY -> DAYS_IN_MONTH;
            case QUARTERLY -> 3 * DAYS_IN_MONTH;
            case BI_ANNUALLY -> 6 * DAYS_IN_MONTH;
            case ANNUALLY -> DAYS_IN_YEAR;
            case CUSTOM -> switch (customUnit) {
                case DAYS -> interval;
                case WEEKS -> interval * 7;
                case MONTHS -> interval * DAYS_IN_MONTH;
                case QUARTERS -> interval * 3 * DAYS_IN_MONTH;
                case YEARS -> interval * DAYS_IN_YEAR;
                default -> throw new IllegalArgumentException("Unsupported custom unit: " + customUnit);
            };
        };
    }

    private void validateMoratoriumPeriod(LoanModel loanDetails, int daysInYear) {
        if (!Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq()) ||
                loanDetails.getMoratoriumValue() == null ||
                loanDetails.getMoratoriumValue() == 0) {
            return;
        }

        if ("WEEKS".equals(loanDetails.getMoratoriumPeriod()) &&
                LoanRepaymentFrequency.MONTHLY.equals(loanDetails.getRepaymentFrequency())) {

            if (loanDetails.getMoratoriumValue() >= 4) {
                return;
            } else {
                throw new IllegalArgumentException(
                        String.format(
                                "Invalid moratorium: %d weeks is less than monthly repayment frequency. Minimum required: 4 weeks (equivalent to 1 month).",
                                loanDetails.getMoratoriumValue()
                        )
                );
            }
        }
        int moratoriumDays = convertPeriodToDays(
                loanDetails.getMoratoriumValue(),
                loanDetails.getMoratoriumPeriod(),
                daysInYear
        );

        int repaymentFreqDays = convertRepaymentFrequencyToDays(
                loanDetails.getRepaymentFrequency(),
                daysInYear
        );

        if (moratoriumDays < repaymentFreqDays) {
            String suggestion = generateValidationSuggestion(
                    loanDetails.getMoratoriumValue(),
                    loanDetails.getMoratoriumPeriod(),
                    loanDetails.getRepaymentFrequency(),
                    repaymentFreqDays,
                    daysInYear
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

    private int convertPeriodToDays(int value, String period, int years) {
        return switch (period) {
            case "DAYS" -> value * 1;
            case "WEEKS" -> value * 7;
            case "MONTHS" -> value * 30;
            case "YEARS" -> value * years;
            default -> throw new IllegalArgumentException("Unsupported period type: " + period);
        };


    }

    private int convertRepaymentFrequencyToDays(LoanRepaymentFrequency frequency, int years) {
        return switch (frequency) {
            case DAILY -> 1;
            case WEEKLY -> 7;
            case MONTHLY -> 30;
            case QUARTERLY -> 90;
            case BI_ANNUALLY -> 180;
            case ANNUALLY -> years;
            case CUSTOM ->
                    throw new IllegalArgumentException("CUSTOM frequency requires special handling for validation");
            default -> throw new IllegalArgumentException("Unsupported repayment frequency: " + frequency);
        };
    }

    private boolean isMonthlyRepaymentWithWeeklyMoratorium(LoanModel loanDetails) {
        return "MONTHLY".equals(loanDetails.getRepaymentFrequency().name()) &&
                "WEEKS".equals(loanDetails.getMoratoriumPeriod());
    }


    private String generateValidationSuggestion(
            int moratoriumValue,
            String moratoriumPeriod,
            LoanRepaymentFrequency repaymentFrequency,
            int repaymentFreqDays,
            int daysInYear) {

        return switch (moratoriumPeriod) {
            case "DAYS" -> String.format("Minimum required: %d days.", repaymentFreqDays);
            case "WEEKS" -> {
                if ("MONTHLY".equals(repaymentFrequency.name())) {
                    yield "Minimum required: 4 weeks (equivalent to 1 month).";
                } else {
                    int minWeeks = (int) Math.ceil((double) repaymentFreqDays / 7);
                    yield String.format("Minimum required: %d weeks.", minWeeks);
                }
            }
            case "MONTHS" -> {
                int minMonths = (int) Math.ceil((double) repaymentFreqDays / 30);
                yield String.format("Minimum required: %d months.", minMonths);
            }
            case "YEARS" -> {
                int minYears = (int) Math.ceil((double) repaymentFreqDays / daysInYear);
                yield String.format("Minimum required: %d years.", minYears);
            }
            default -> "Please use a valid moratorium period.";
        };
    }

    private List<LoanRepaymentScheduleDto> processBulletRePayment(
            LoanModel loanDetails,
            LocalDate startDate,
            BigDecimal loanPrincipal,
            ProductResponseDto product,
            ScheduleGenerationContext context
    ) {
        if (context.hasFixedDueDates() && context.getFixedDueDates().size() > 1) {
            return processPrincipalRepayment(loanDetails, startDate, loanPrincipal, product, context);
        }

        List<LoanRepaymentScheduleDto> schedule = new ArrayList<>();
        int gracePeriod = getGracePeriodInDays(product);
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");

        BigDecimal ratePerAnnum = loanDetails.getInterestRate()
                .divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        LocalDate tenorAnchorStartDate;
        LocalDate maturityDate;
        if (context.hasFixedDueDates()) {
            tenorAnchorStartDate = context.getFixedScheduleStartDates().get(0);
            maturityDate = context.getFixedDueDates().get(0);
            startDate = tenorAnchorStartDate;
        } else {
            tenorAnchorStartDate = context.getTenorAnchorStartDate(startDate);
            maturityDate = resolveScheduleEndDate(
                    loanDetails,
                    context,
                    tenorAnchorStartDate,
                    loanDetails.getTenorValue()
            );
        }

        log.info("Bullet schedule - startDate: {}, tenorAnchorStartDate: {}, maturityDate: {}",
                startDate, tenorAnchorStartDate, maturityDate);

        if (!maturityDate.isAfter(startDate)) {
            throw new BadRequestException(String.format(
                    "Loan maturity date must be after start date for bullet repayment - startDate: %s, maturityDate: %s",
                    startDate, maturityDate));
        }

        long periodDays = ChronoUnit.DAYS.between(startDate, maturityDate);
        long totalLoanDays = context.isBackdatedStart()
                ? periodDays
                : computeTotalLoanDays(
                        startDate,
                        loanDetails.getTenorValue(),
                        loanDetails.getTenorPeriod().name().toUpperCase()
                );

        long totalEffectiveDays;
        if (isFiscalPeriodEnabled) {
            FiscalPeriodResponseDto.FiscalPeriodResponseData fiscalData =
                    fiscalPeriodByDateCount(loanDetails, startDate, totalLoanDays);
            assert fiscalData != null;
            totalEffectiveDays = fiscalData.getTotal_days();
        } else {
            totalEffectiveDays = periodDays;
        }

        BigDecimal totalInterest = loanPrincipal
                .multiply(ratePerAnnum)
                .multiply(BigDecimal.valueOf(totalEffectiveDays))
                .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        log.info("Total interest calculated as: {} ratePerAnnum {} totalEffectiveDays {} daysInYear {}",
                totalInterest, ratePerAnnum, totalEffectiveDays, daysInYear);

        BulletType bulletType = loanDetails.getBulletType() != null
                ? loanDetails.getBulletType()
                : BulletType.NO_REPAYMENT;

        LoanRepaymentScheduleDto dto = createScheduleDto(loanDetails, maturityDate, gracePeriod);
        dto.setScheduleStartDate(startDate);

        switch (bulletType) {
            case PRINCIPAL_REPAYMENT -> {
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(loanPrincipal));
                dto.setPrincipal(roundBigDecimalAmount(loanPrincipal));
                dto.setInterest(roundBigDecimalAmount(totalInterest));
                dto.setTotalAmount(roundBigDecimalAmount(loanPrincipal.add(totalInterest)));
                dto.setTotalOutstandingBalance(roundBigDecimalAmount(loanPrincipal));
                dto.setOutstandingPrincialBalance(BigDecimal.ZERO);
            }

            case INTEREST_REPAYMENT -> {
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(loanPrincipal));
                dto.setInterest(roundBigDecimalAmount(totalInterest));
                dto.setPrincipal(roundBigDecimalAmount(loanPrincipal));
                dto.setTotalAmount(roundBigDecimalAmount(loanPrincipal.add(totalInterest)));
                dto.setTotalOutstandingBalance(roundBigDecimalAmount(loanPrincipal));
                dto.setOutstandingPrincialBalance(BigDecimal.ZERO);
            }

            case NO_REPAYMENT -> {
                dto.setOpeningPrincialBalance(roundBigDecimalAmount(loanPrincipal));
                dto.setPrincipal(roundBigDecimalAmount(loanPrincipal));
                dto.setInterest(roundBigDecimalAmount(totalInterest));
                dto.setTotalAmount(roundBigDecimalAmount(loanPrincipal.add(totalInterest)));
                dto.setOutstandingPrincialBalance(BigDecimal.ZERO);
                dto.setTotalOutstandingBalance(roundBigDecimalAmount(loanPrincipal));
            }

            default -> throw new IllegalArgumentException("Unsupported bullet type: " + bulletType);
        }

        schedule.add(dto);
        return schedule;
    }


    public BigDecimal calculateEMI(
            BigDecimal loanPrincipal,
            BigDecimal ratePerAnnum,
            int freqPerYear,
            int repaymentPeriods,
            LocalDate loanStartDate,
            ProductResponseDto product, String interestComputeType) {
        BigDecimal avgPeriodRate = calculateAveragePeriodRate(
                ratePerAnnum, freqPerYear, repaymentPeriods, loanStartDate, product, interestComputeType);
        BigDecimal onePlusRate = BigDecimal.ONE.add(avgPeriodRate);
        BigDecimal onePlusRatePowerN = onePlusRate.pow(repaymentPeriods);
        return loanPrincipal
                .multiply(avgPeriodRate)
                .multiply(onePlusRatePowerN)
                .divide(onePlusRatePowerN.subtract(BigDecimal.ONE),
                        CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
    }


    private BigDecimal calculateAveragePeriodRate(
            BigDecimal ratePerAnnum, int freqPerYear, int repaymentPeriods, LocalDate startDate, ProductResponseDto product, String interestComputeType) {
        LocalDate currentDate = startDate;
        BigDecimal totalPeriodRate = BigDecimal.ZERO;
        for (int i = 0; i < repaymentPeriods; i++) {
            LocalDate nextDate = getNextPaymentDate(currentDate, freqPerYear);
            long daysInPeriod = ChronoUnit.DAYS.between(currentDate, nextDate);
//            int daysInYear = getDaysInYear(currentDate, nextDate);
            BigDecimal periodRate = ratePerAnnum
                    .multiply(BigDecimal.valueOf(daysInPeriod))
                    .divide(getDayCountFraction(interestComputeType, product, currentDate, nextDate), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            totalPeriodRate = totalPeriodRate.add(periodRate);
            currentDate = nextDate;
        }
        return totalPeriodRate.divide(BigDecimal.valueOf(repaymentPeriods),
                CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
    }

    private int getDaysInYear(LocalDate startDate, LocalDate endDate) {
        LocalDate midPoint = startDate.plusDays(ChronoUnit.DAYS.between(startDate, endDate) / 2);
        return midPoint.isLeapYear() ? 366 : 365;
    }

    private LocalDate getNextPaymentDate(LocalDate currentDate, int freqPerYear) {
        switch (freqPerYear) {
            case 12:
                return currentDate.plusMonths(1);     // Monthly
            case 4:
                return currentDate.plusMonths(3);     // Quarterly
            case 2:
                return currentDate.plusMonths(6);     // Semi-annually
            case 1:
                return currentDate.plusYears(1);      // Annually
            default:
                // For other frequencies, use days approximation
                int daysPerPeriod = 365 / freqPerYear;
                return currentDate.plusDays(daysPerPeriod);
        }
    }


    private void updateLoanRepaymentSchedule(UUID loanId, List<LoanRepaymentScheduleDto> loanRepaymentSchedule,
                                             LoanModel loanDetails, LocalDate startDate, boolean moveAccrualsToNewSchedule,
                                             Boolean isLoanModification) {

        if (Boolean.TRUE.equals(isLoanModification)  && moveAccrualsToNewSchedule && loanId != null) {
            List<LoanRepaymentScheduleModel> allExisting = loanRepaymentScheduleRepository
                    .findByLoanIdOrderByDueDateAsc(loanId);

            List<LoanRepaymentScheduleModel> keptModels = allExisting.stream()
                    .filter(m -> !isNotDueSchedule(m))
                    .toList();

            Set<LocalDate> keptDueDates = keptModels.stream()
                    .map(LoanRepaymentScheduleModel::getDueDate)
                    .collect(java.util.stream.Collectors.toSet());

            List<LoanRepaymentScheduleDto> newEntries = new ArrayList<>(loanRepaymentSchedule.stream()
                    .filter(s -> !keptDueDates.contains(s.getDueDate()))
                    .toList());

            if (!newEntries.isEmpty()) {
                BigDecimal accruedFromNotDue = Boolean.TRUE.equals(moveAccrualsToNewSchedule)
                        ? allExisting.stream()
                        .filter(m -> m.getLoanStatus() == LoanRepaymentStatus.NOT_DUE)
                        .map(m -> m.getInterestAccrued() != null ? m.getInterestAccrued() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        : BigDecimal.ZERO;
                newEntries.get(0).setAccuredInterest(accruedFromNotDue);
            }

            loanRepaymentScheduleRepository.deleteNotDueByLoanId(loanId);

            // Seed with keptModels so DUE/PAID/PARTIALLY_PAID are explicitly re-saved ("moved")
            List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = new ArrayList<>(keptModels);
            for (LoanRepaymentScheduleDto dto : newEntries) {
                BigDecimal accrued = addAccruedInterestToInterestOnModification
                        && dto.getAccuredInterest() != null ? dto.getAccuredInterest() : BigDecimal.ZERO;
                BigDecimal scheduledInterest = dto.getInterest() != null ? dto.getInterest() : BigDecimal.ZERO;
                LoanRepaymentScheduleModel model = new LoanRepaymentScheduleModel();
                model.setGracePeriod(dto.getGracePeriod());
                model.setDueDate(dto.getDueDate());
                model.setScheduleStartDate(dto.getScheduleStartDate());
                model.setTotalAmount(dto.getTotalAmount() != null ? dto.getTotalAmount().add(accrued) : accrued);
                model.setPrincipal(dto.getPrincipal());
                model.setInterest(scheduledInterest.add(accrued));
                model.setPaymentStatus(dto.getPaymentStatus());
                model.setLoanStatus(dto.getLoanStatus());
                model.setCreatedBy(dto.getCreatedBy());
                model.setCreatedById(dto.getCreatedById());
                model.setDateCreated(dto.getDateCreated());
                model.setLastModifiedBy(dto.getLastModifiedBy());
                model.setLastModifiedById(dto.getLastModifiedById());
                model.setLastModifiedDate(dto.getLastModifiedDate());
                model.setLoanId(dto.getLoanId());
                model.setCurrency(dto.getCurrency());
                model.setTenantId(dto.getTenantId());
                model.setOpeningPrincipalBalance(dto.getOpeningPrincialBalance());
                model.setOutstandingPrincipalBalance(dto.getOutstandingPrincialBalance());
                model.setInterestAccrued(dto.getAccuredInterest());
                model.setDeferredInterest(dto.getDeferredInterest());
                model.setPeriodsInDay(dto.getPeriodsInDay());
                model.setTotalOutstandingBalance(dto.getTotalOutstandingBalance());
                loanRepaymentScheduleModels.add(model);
            }
            this.loanRepaymentScheduleRepository.saveAll(loanRepaymentScheduleModels);
            if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumExpiryDate() != null) {
                this.loanRepository.save(loanDetails);
            }
            return;
        }

        if (moveAccrualsToNewSchedule) {
            BigDecimal totalInterestOnLoan = this.loanRepaymentScheduleRepository.getAccruedInterestSum(loanId);
            loanRepaymentSchedule.get(0).setAccuredInterest(totalInterestOnLoan);
        } else {
            loanRepaymentSchedule.get(0).setAccuredInterest(BigDecimal.ZERO);
        }
        this.loanRepaymentScheduleRepository.deleteByLoanId(loanId);

        List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = new ArrayList<>();
        for (LoanRepaymentScheduleDto LoanRepaymentScheduleDto : loanRepaymentSchedule) {
            if (loanDetails.getRepaymentAcct() != null && !loanDetails.getRepaymentAcct().isEmpty()) {

            }
            LoanRepaymentScheduleModel loanRepaymentScheduleModel = new LoanRepaymentScheduleModel();
            loanRepaymentScheduleModel.setGracePeriod(LoanRepaymentScheduleDto.getGracePeriod());
            loanRepaymentScheduleModel.setDueDate(LoanRepaymentScheduleDto.getDueDate());
            loanRepaymentScheduleModel.setScheduleStartDate(LoanRepaymentScheduleDto.getScheduleStartDate());
            loanRepaymentScheduleModel.setTotalAmount(LoanRepaymentScheduleDto.getTotalAmount());
            loanRepaymentScheduleModel.setPrincipal(LoanRepaymentScheduleDto.getPrincipal());
            loanRepaymentScheduleModel.setInterest(LoanRepaymentScheduleDto.getInterest());
            loanRepaymentScheduleModel.setPaymentStatus(LoanRepaymentScheduleDto.getPaymentStatus());
            loanRepaymentScheduleModel.setLoanStatus(LoanRepaymentScheduleDto.getLoanStatus());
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
            loanRepaymentScheduleModel.setDeferredInterest(LoanRepaymentScheduleDto.getDeferredInterest());
            loanRepaymentScheduleModel.setPeriodsInDay(LoanRepaymentScheduleDto.getPeriodsInDay());
            loanRepaymentScheduleModel.setTotalOutstandingBalance(LoanRepaymentScheduleDto.getTotalOutstandingBalance());
            loanRepaymentScheduleModels.add(loanRepaymentScheduleModel);
        }
        this.loanRepaymentScheduleRepository.saveAll(loanRepaymentScheduleModels);
        if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumExpiryDate() != null) {
            this.loanRepository.save(loanDetails);
        }
    }

    public void updateLoanRepaymentScheduleForInterestOnlyLiquidation(UUID loanId, List<LoanRepaymentScheduleDto> loanRepaymentSchedule,
                                                                      LoanModel loanDetails, LocalDate startDate,
                                                                      boolean moveAccrualsToNewSchedule) {
        if (moveAccrualsToNewSchedule && !loanRepaymentSchedule.isEmpty()) {
            BigDecimal totalInterestOnLoan = this.loanRepaymentScheduleRepository.getAccruedInterestSum(loanId);
            loanRepaymentSchedule.get(0).setAccuredInterest(totalInterestOnLoan == null ? BigDecimal.ZERO : totalInterestOnLoan);
        } else if (!loanRepaymentSchedule.isEmpty()) {
            loanRepaymentSchedule.get(0).setAccuredInterest(BigDecimal.ZERO);
        }

        this.loanRepaymentScheduleRepository.deleteNonFullyPaidByLoanId(loanId);

        List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = new ArrayList<>();
        for (LoanRepaymentScheduleDto dto : loanRepaymentSchedule) {
            LoanRepaymentScheduleModel model = new LoanRepaymentScheduleModel();
            model.setGracePeriod(dto.getGracePeriod());
            model.setDueDate(dto.getDueDate());
            model.setScheduleStartDate(dto.getScheduleStartDate());
            model.setTotalAmount(dto.getTotalAmount());
            model.setPrincipal(dto.getPrincipal());
            model.setInterest(dto.getInterest());
            model.setPaymentStatus(dto.getPaymentStatus());
            model.setLoanStatus(dto.getLoanStatus());
            model.setCreatedBy(dto.getCreatedBy());
            model.setCreatedById(dto.getCreatedById());
            model.setDateCreated(dto.getDateCreated());
            model.setLastModifiedBy(dto.getLastModifiedBy());
            model.setLastModifiedById(dto.getLastModifiedById());
            model.setLastModifiedDate(dto.getLastModifiedDate());
            model.setLoanId(dto.getLoanId());
            model.setCurrency(dto.getCurrency());
            model.setTenantId(dto.getTenantId());
            model.setOpeningPrincipalBalance(dto.getOpeningPrincialBalance());
            model.setOutstandingPrincipalBalance(dto.getOutstandingPrincialBalance());
            model.setInterestAccrued(dto.getAccuredInterest());
            model.setDeferredInterest(dto.getDeferredInterest());
            model.setPeriodsInDay(dto.getPeriodsInDay());
            model.setTotalOutstandingBalance(dto.getTotalOutstandingBalance());
            loanRepaymentScheduleModels.add(model);
        }

        this.loanRepaymentScheduleRepository.saveAll(loanRepaymentScheduleModels);
        if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumExpiryDate() != null) {
            this.loanRepository.save(loanDetails);
        }
    }

    private void updateLoanRepaymentScheduleForModification(UUID loanId, List<LoanRepaymentScheduleDto> newSchedule,
                                                            LoanModel loanDetails, LocalDate startDate,
                                                            boolean moveAccrualsToNewSchedule) {
        if (moveAccrualsToNewSchedule) {
            List<LoanRepaymentScheduleModel> notDueSchedules = loanRepaymentScheduleRepository
                    .findAllByLoanIdAndPaymentStatusOrderByDueDateAsc(loanId, LoanRepaymentStatus.NOT_DUE);
            BigDecimal accruedFromNotDue = notDueSchedules.stream()
                    .map(s -> s.getInterestAccrued() != null ? s.getInterestAccrued() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            newSchedule.get(0).setAccuredInterest(accruedFromNotDue);
        } else {
            newSchedule.get(0).setAccuredInterest(BigDecimal.ZERO);
        }

        // Only soft-delete NOT_DUE schedules; DUE, PAID, PARTIALLY_PAID schedules remain
        loanRepaymentScheduleRepository.deleteNotDueByLoanId(loanId);

        List<LoanRepaymentScheduleModel> models = new ArrayList<>();
        for (LoanRepaymentScheduleDto dto : newSchedule) {
            BigDecimal accrued = addAccruedInterestToInterestOnModification
                    && dto.getAccuredInterest() != null ? dto.getAccuredInterest() : BigDecimal.ZERO;
            BigDecimal scheduledInterest = dto.getInterest() != null ? dto.getInterest() : BigDecimal.ZERO;
            LoanRepaymentScheduleModel model = new LoanRepaymentScheduleModel();
            model.setGracePeriod(dto.getGracePeriod());
            model.setDueDate(dto.getDueDate());
            model.setScheduleStartDate(dto.getScheduleStartDate());
            model.setTotalAmount(dto.getTotalAmount() != null ? dto.getTotalAmount().add(accrued) : accrued);
            model.setPrincipal(dto.getPrincipal());
            model.setInterest(scheduledInterest.add(accrued));
            model.setPaymentStatus(dto.getPaymentStatus());
            model.setCreatedBy(dto.getCreatedBy());
            model.setCreatedById(dto.getCreatedById());
            model.setDateCreated(dto.getDateCreated());
            model.setLastModifiedBy(dto.getLastModifiedBy());
            model.setLastModifiedById(dto.getLastModifiedById());
            model.setLastModifiedDate(dto.getLastModifiedDate());
            model.setLoanId(dto.getLoanId());
            model.setCurrency(dto.getCurrency());
            model.setTenantId(dto.getTenantId());
            model.setOpeningPrincipalBalance(dto.getOpeningPrincialBalance());
            model.setOutstandingPrincipalBalance(dto.getOutstandingPrincialBalance());
            model.setInterestAccrued(dto.getAccuredInterest());
            model.setDeferredInterest(dto.getDeferredInterest());
            model.setPeriodsInDay(dto.getPeriodsInDay());
            model.setTotalOutstandingBalance(dto.getTotalOutstandingBalance());
            models.add(model);
        }
        this.loanRepaymentScheduleRepository.saveAll(models);
        if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumExpiryDate() != null) {
            this.loanRepository.save(loanDetails);
        }
    }

    public List<LoanRepaymentScheduleDto> generateLoanRepaymentSchedule(RepaymentScheduleRequestDto request,
                                                                        Boolean isLoanRequest,
                                                                        Boolean isLoanModification, Boolean isPartialLiquidation, Boolean moveAccrualsToNewSchedule) {

        if (Boolean.TRUE.equals(isLoanModification)) {
            return generateModificationSchedule(request, isLoanRequest, moveAccrualsToNewSchedule);
        }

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
            requestModel.setRepaymentStartDateBehavior(request.getRepaymentStartDateBehavior());
            requestModel.setProductId(request.getProductId());
            if (request.getCustomStartDate() != null) {
                requestModel.setRepaymentStartDate(request.getCustomStartDate().toLocalDateTime().toLocalDate());
            } else {
                requestModel.setRepaymentStartDate(request.getRepaymentStartDate());
            }
            requestModel.setCustomTenor(request.getCustomTenor());
            requestModel.setCustomTenorDuration(request.getCustomTenorDuration());
            return generateLoanRepaymentScheduleForModification(requestModel, isLoanRequest,
                    isLoanModification, moveAccrualsToNewSchedule);
        } else {

            LoanModel oldLoanRequest = loanRepository.findById(request.getLoanId())
                    .orElseThrow(() -> new NotFoundException("Loan not found"));

            LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator
                    .calculate(oldLoanRequest, true);


            boolean shouldGenerateNewSchedule = atLeastOneLoanTermChanged(request, oldLoanRequest, loanOutstandingBalanceDto);


            if (shouldGenerateNewSchedule) {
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
                            .map(model -> {
                                LoanRepaymentScheduleDto dto = modelMapper.map(model, LoanRepaymentScheduleDto.class);
                                dto.setOpeningPrincialBalance(model.getOpeningPrincipalBalance());
                                dto.setOutstandingPrincialBalance(model.getOutstandingPrincipalBalance());
                                return dto;
                            })
                            .toList();
                }
                boolean tenorChangedForModification = hasTenorChangeForModification(oldLoanRequest, request);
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
                oldLoanRequest.setRepaymentStartDateBehavior(request.getRepaymentStartDateBehavior());
                checkRepaymentPatternChange(oldLoanRequest, request);
                oldLoanRequest.setCustomTenor(request.getCustomTenor());
                oldLoanRequest.setCustomTenorDuration(request.getCustomTenorDuration());
                oldLoanRequest.setIsSlab(false);
                if (tenorChangedForModification) {
                    oldLoanRequest.setLoanMaturityDate(null);
                }

                return generateLoanRepaymentScheduleForModification(oldLoanRequest, isLoanRequest,
                        isLoanModification, moveAccrualsToNewSchedule);
            } else {
                return loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(oldLoanRequest.getLoanId())
                        .stream()
                        .map(model -> {
                            LoanRepaymentScheduleDto dto = modelMapper.map(model, LoanRepaymentScheduleDto.class);
                            dto.setOpeningPrincialBalance(model.getOpeningPrincipalBalance());
                            dto.setOutstandingPrincialBalance(model.getOutstandingPrincipalBalance());
                            return dto;
                        })
                        .toList();
            }
        }
    }


    private boolean isTenorPeriodChanged(RepaymentScheduleRequestDto request, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        return !Objects.equals(request.getTenorPeriod(), LoanTenorPeriod.DAYS);
    }

    private boolean isTenorValueChanged(RepaymentScheduleRequestDto request, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        return !Objects.equals(request.getTenorValue(), loanOutstandingBalanceDto.getRemainingTenorCountInDays());
    }

    private boolean isRepaymentFrequencyChanged(RepaymentScheduleRequestDto loanRequestModel, LoanModel existingLoan) {
        if (loanRequestModel.getRepaymentFrequency() == null || existingLoan.getRepaymentFrequency() == null) {
            return false;
        }
        return !Objects.equals(loanRequestModel.getRepaymentFrequency(), existingLoan.getRepaymentFrequency());
    }

    private boolean isRepaymentPatternChanged(RepaymentScheduleRequestDto loanRequestModel, LoanModel existingLoan) {
        if (loanRequestModel.getRepaymentPattern() == null || existingLoan.getRepaymentPattern() == null) {
            return false;
        }
        return !Objects.equals(loanRequestModel.getRepaymentPattern(), existingLoan.getRepaymentPattern());
    }

    private boolean isPrincipalChanged(RepaymentScheduleRequestDto loanRequestModel, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        return loanRequestModel.getPrincipal() != null &&
                loanOutstandingBalanceDto.getTotalPrincipalOwed() != null &&
                loanRequestModel.getPrincipal().compareTo(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed()) != 0;
    }

    private List<LoanRepaymentScheduleDto> generateModificationSchedule(RepaymentScheduleRequestDto request,
                                                                        Boolean isLoanRequest,
                                                                        Boolean moveAccrualsToNewSchedule) {
        LoanModel existingLoan = loanRepository.findById(request.getLoanId())
                .orElseThrow(() -> new NotFoundException("Loan not found"));
        boolean tenorChangedForModification = hasTenorChangeForModification(existingLoan, request);

        existingLoan.setInterestRate(request.getInterestRate());
        existingLoan.setTenorValue(request.getTenorValue());
        existingLoan.setTenorPeriod(request.getTenorPeriod());
        existingLoan.setIsMoratoriumReq(request.getIsMoratoriumReq());
        existingLoan.setMoratoriumValue(request.getMoratoriumValue());
        existingLoan.setMoratoriumPeriod(request.getMoratoriumPeriod());
        existingLoan.setMoratoriumDuration(request.getMoratoriumDuration());
        existingLoan.setRepaymentFrequency(request.getRepaymentFrequency());
        existingLoan.setPrincipal(request.getPrincipal());
        existingLoan.setEquityContribution(request.getEquityContribution());
        existingLoan.setRepaymentPattern(request.getRepaymentPattern());
        existingLoan.setGracePeriod(request.getGracePeriod());
        existingLoan.setIsGraceReq(request.getIsGraceReq());
        existingLoan.setBulletType(request.getBulletType());
        existingLoan.setGraceValue(request.getGraceValue());
        existingLoan.setProductId(request.getProductId());
        existingLoan.setRepaymentStartDateBehavior(request.getRepaymentStartDateBehavior());
        checkRepaymentPatternChange(existingLoan, request);
        existingLoan.setCustomTenor(request.getCustomTenor());
        existingLoan.setCustomTenorDuration(request.getCustomTenorDuration());
        existingLoan.setLoanRequestType(LoanRequestType.MODIFICATION);
        existingLoan.setIsSlab(false);
        if (tenorChangedForModification) {
            existingLoan.setLoanMaturityDate(null);
        }

        return generateLoanRepaymentScheduleForModification(existingLoan, isLoanRequest, true, moveAccrualsToNewSchedule);
    }

    private void checkRepaymentPatternChange(LoanModel oldLoanRequest, RepaymentScheduleRequestDto request) {
        if (request.getCustomStartDate() != null) {
            oldLoanRequest.setRepaymentStartDate(request.getCustomStartDate().toLocalDateTime().toLocalDate());
        } else {
            oldLoanRequest.setRepaymentStartDate(request.getRepaymentStartDate());
        }

    }

    private boolean atLeastOneLoanTermChanged(RepaymentScheduleRequestDto loanRequestModel, LoanModel existingLoan, LoanOutstandingBalanceDto loanOutstandingBalanceDto) {
        boolean principalChanged = isPrincipalChanged(loanRequestModel, loanOutstandingBalanceDto);
        boolean tenorPeriodChanged = isTenorPeriodChanged(loanRequestModel, loanOutstandingBalanceDto);
        boolean tenorValueChanged = isTenorValueChanged(loanRequestModel, loanOutstandingBalanceDto);
        boolean interestRateChanged = loanRequestModel.getInterestRate() != null &&
                existingLoan.getInterestRate() != null &&
                loanRequestModel.getInterestRate().compareTo(existingLoan.getInterestRate()) != 0;

        boolean repaymentFrequencyChanged = isRepaymentFrequencyChanged(loanRequestModel, existingLoan);
        boolean repaymentPatternChanged = isRepaymentPatternChanged(loanRequestModel, existingLoan);
        return principalChanged || tenorPeriodChanged || tenorValueChanged ||
                interestRateChanged || repaymentFrequencyChanged || repaymentPatternChanged;
    }


    private LocalDate resolveScheduleStartDate(
            ScheduleGenerationContext context,
            LocalDate startDate,
            List<LocalDate> dueDates,
            int periodIndex
    ) {
        if (context.hasFixedDueDates()) {
            return context.getFixedScheduleStartDates().get(periodIndex);
        }
        return periodIndex == 0 ? startDate : dueDates.get(periodIndex - 1);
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
        dto.setLoanStatus(LoanRepaymentStatus.NOT_DUE);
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

    private LocalDate adjustToSameDay(LocalDate date, int dayOfMonth) {
        int lastDay = date.lengthOfMonth();
        int adjustedDay = Math.min(dayOfMonth, lastDay);
        return date.withDayOfMonth(adjustedDay);
    }

    private LocalDate calculateDueDate(LocalDate loanEndDate, LocalDate startDate, String frequency, int installment, int interval, LoanModel loanModel, boolean is30E) {
        if ("CUSTOM".equals(frequency)) {
            LocalDate customDate = calculateCustomDueDate(loanModel.getRepaymentStartDate(), startDate, loanEndDate, interval * installment, loanModel.getCustomTenorDuration());
            return customDate.isAfter(loanEndDate) ? loanEndDate : customDate;
        }

        LocalDate computedDate = switch (frequency.toUpperCase()) {
            case "DAILY" -> startDate.plusDays(installment);
            case "WEEKLY" -> startDate.plusWeeks(installment);
            case "MONTHLY" -> startDate.plusMonths(installment);
            case "QUARTERLY" -> startDate.plusMonths(installment * 3L);
            case "BI_ANNUALLY" -> startDate.plusMonths(installment * 6L);
            case "ANNUALLY" -> startDate.plusYears(installment);
            default -> throw new BadRequestException("Invalid repayment frequency: " + frequency);
        };
        return computedDate.isAfter(loanEndDate) ? loanEndDate : computedDate;
    }

//    private LocalDate calculateDueDate(LocalDate loanEndDate, LocalDate startDate,  String frequency, int installment, int interval, LoanModel loanModel, boolean is30E) {
//        if ("CUSTOM".equals(frequency)) {
//            return calculateCustomDueDate(loanModel.getRepaymentStartDate(), startDate, loanEndDate, interval * installment, loanModel.getCustomTenorDuration());
//        }
//        return switch (frequency.toUpperCase()) {
//            case "DAILY" -> startDate.plusDays(installment);
//            case "WEEKLY" -> startDate.plusWeeks(installment);
//            case "MONTHLY" -> startDate.plusMonths(installment);
//            case "QUARTERLY" -> startDate.plusMonths(installment * 3L);
//            case "BI_ANNUALLY" -> startDate.plusMonths(installment * 6L);
//            case "ANNUALLY" -> startDate.plusYears(installment);
//            default -> throw new BadRequestException("Invalid repayment frequency: " + frequency);
//        };
//    }

    private LocalDate calculateCustomDueDate(LocalDate repaymentStartDate, LocalDate bookingDate, LocalDate loanendDate, int interval, LoanCustomTenorPeriod period) {
        if (repaymentStartDate == null || bookingDate == null || loanendDate == null || period == null) {
            throw new IllegalArgumentException("Parameters cannot be null");
        }
        if (interval <= 0) {
            throw new IllegalArgumentException("Interval must be positive");
        }

        long daysBetween = ChronoUnit.DAYS.between(bookingDate, repaymentStartDate);

        LocalDate calculatedDueDate;
        if (repaymentStartDate.isAfter(bookingDate)) {
            calculatedDueDate = bookingDate.plusDays(daysBetween);
        } else {
            calculatedDueDate = switch (period) {
                case DAYS -> bookingDate.plusDays(interval);
                case WEEKS -> bookingDate.plusWeeks(interval);
                case MONTHS -> bookingDate.plusMonths(interval);
                case QUARTERS -> bookingDate.plusMonths(interval * 3L);
                case YEARS -> bookingDate.plusYears(interval);
                default -> throw new IllegalArgumentException("Invalid custom frequency period: " + period);
            };
        }

        if (calculatedDueDate.isAfter(loanendDate)) {
            return loanendDate;
        }

        return calculatedDueDate;
    }

    private boolean isInvalidScheduleLoanDetails(LoanModel loan) {
        boolean bulletPattern = LoanRepaymentPattern.BULLET.equals(loan.getRepaymentPattern());
        return loan.getRepaymentPattern() == null
                || loan.getTenorValue() == 0
                || loan.getTenorPeriod() == null
                || (!bulletPattern && loan.getRepaymentFrequency() == null);
    }

    private void validateLoanDetails(LoanModel loan, boolean isLoanRequest) {
        if (isInvalidScheduleLoanDetails(loan)) {
            throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
        }
        if (isLoanRequest && LoanRequestType.BOOKING.equals(loan.getLoanRequestType()) && loan.getInterestValueScheduledDate() != null) {
            LocalDate interestValueScheduledDate = loan.getInterestValueScheduledDate().toLocalDateTime().toLocalDate();
            if (!fiscalPolicyService.isBusinessDay(interestValueScheduledDate)) {
                throw new BadRequestException("Interest value scheduled date must be a business day");
            }
            if (!fiscalPolicyService.isWithinCurrentFiscalYear(interestValueScheduledDate)) {
                throw new BadRequestException("Interest value scheduled date must be within current fiscal period");
            }
        }
        if ((loan.getInterestValueScheduledDate() != null && String.valueOf(loan.getInterestValueScheduledDate()).isEmpty())
                && (loan.getDisburseDate() != null || String.valueOf(loan.getDisburseDate()).isEmpty())
                && loan.getInterestValueScheduledDate().toLocalDateTime().isBefore(loan.getDisburseDate().toLocalDateTime())) {
            throw new BadRequestException("Interest value scheduled date cannot be before disbursement date");
        }
        // Validate that the gap between interestValueScheduledDate and booking date is not less than the moratorium duration
        if (isLoanRequest && LoanRequestType.BOOKING.equals(loan.getLoanRequestType()) && Boolean.TRUE.equals(loan.getIsMoratoriumReq())
                && loan.getMoratoriumValue() != null && loan.getMoratoriumValue() > 0
                && loan.getMoratoriumPeriod() != null
                && loan.getInterestValueScheduledDate() != null
                && MoratoriumDuration.INCLUDED_IN_LOAN.equals(loan.getMoratoriumDuration())) {
            LocalDate bookingDate = getAndValidateBusinessDate();
            LocalDate scheduledDate = loan.getInterestValueScheduledDate().toLocalDateTime().toLocalDate();

            if (scheduledDate.isBefore(bookingDate)) {
                long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(scheduledDate, bookingDate);
                int moratoriumDays = convertPeriodToDays(loan.getMoratoriumValue(), loan.getMoratoriumPeriod(), 365);

                if (daysBetween < moratoriumDays) {
                    log.error("The gap between interestValueScheduledDate ({}) and booking date ({}) is {} days, " +
                                    "which is less than the moratorium duration of {} days (moratoriumValue: {}, moratoriumPeriod: {})",
                            scheduledDate, bookingDate, daysBetween, moratoriumDays, loan.getMoratoriumValue(), loan.getMoratoriumPeriod());
                    throw new BadRequestException("The backdated loan effective date must be earlier than the current business date by at least the moratorium period selected. Please adjust your backdated effective date or moratorium period.");
                }
            }
        }

    }


    private long computeTotalLoanDays(LocalDate start, int value, String period) {
        return switch (period.toUpperCase()) {
            case "DAYS" -> value;
            case "WEEKS" -> (long) value * DAYS_IN_WEEK;
            case "MONTHS" -> ChronoUnit.DAYS.between(start, start.plusMonths(value));
            case "YEARS" -> ChronoUnit.DAYS.between(start, start.plusYears(value));
            default -> throw new IllegalArgumentException("Invalid tenor period");
        };
    }


    private int convertMoratoriumToRepaymentPeriods(
            int moratoriumValue,
            String moratoriumPeriod,
            LoanRepaymentFrequency repaymentFrequency,
            int daysInYear
    ) {
        if ("WEEKS".equals(moratoriumPeriod) && LoanRepaymentFrequency.MONTHLY.equals(repaymentFrequency)) {
            return moratoriumValue / 4;
        }
        int moratoriumDays = convertPeriodToDays(moratoriumValue, moratoriumPeriod, daysInYear);
        int repaymentFreqDays = convertRepaymentFrequencyToDays(repaymentFrequency, daysInYear);
        int moratoriumInRepaymentPeriods = moratoriumDays / repaymentFreqDays;
        return Math.max(1, moratoriumInRepaymentPeriods);
    }

    public int calculateCustomRepaymentPeriods(
            LoanTenorPeriod tenorUnit,
            int customInterval,
            LoanCustomTenorPeriod customUnit,
            Timestamp bookingDate,
            LocalDate repaymentStartDate,
            LocalDate endDate,
            String basis // "ACTUAL_365" etc.
    ) {
        if (tenorUnit == LoanTenorPeriod.HOURS) {
            throw new BadRequestException("HOURS not supported for LocalDate. Use LocalDateTime instead.");
        }
        if (customInterval <= 0) {
            throw new BadRequestException("customInterval must be greater than 0");
        }

        final DayCountConvention convention;
        try {
            convention = DayCountConvention.valueOf(basis.toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported day count basis: " + basis);
        }

        LocalDate bookingLocal = bookingDate.toLocalDateTime().toLocalDate();
        if (bookingLocal.isAfter(repaymentStartDate)) {
            throw new BadRequestException("Booking date " + bookingLocal +
                    " must be on or before start date " + repaymentStartDate);
        }

        LocalDate tempDate = repaymentStartDate;
        int periods = bookingLocal.isBefore(repaymentStartDate) ? 1 : 0;
        while (true) {
            LocalDate nextDate = nextDateCalendarEOM(tempDate, customUnit, customInterval);

            if (nextDate.isAfter(endDate)) {
                if (endDate.isAfter(tempDate) && yearFraction(tempDate, endDate, convention) > 0.0) {
                    periods++;
                }
                break;
            }
            if (nextDate.isAfter(tempDate) && yearFraction(tempDate, nextDate, convention) > 0.0) {
                periods++;
            }
            tempDate = nextDate;
        }
        return periods;
    }

    private static LocalDate nextDateCalendarEOM(LocalDate start, LoanCustomTenorPeriod unit, int interval) {
        switch (unit) {
            case DAYS:
                return start.plusDays(interval);
            case WEEKS:
                return start.plusWeeks(interval);
            case MONTHS:
                return addMonthsEOM(start, interval);
            case QUARTERS:
                return addMonthsEOM(start, interval * 3);
            case YEARS:
                return addYearsEOM(start, interval);
            default:
                throw new IllegalArgumentException("Unsupported custom unit: " + unit);
        }
    }

    private static LocalDate addMonthsEOM(LocalDate start, int months) {
        boolean startIsEOM = isEndOfMonth(start);
        LocalDate tentative = start.plusMonths(months);
        if (startIsEOM) return endOfMonth(tentative);
        int dom = start.getDayOfMonth();
        int lastDom = endOfMonth(tentative).getDayOfMonth();
        return tentative.withDayOfMonth(Math.min(dom, lastDom));
    }

    private static LocalDate addYearsEOM(LocalDate start, int years) {
        return addMonthsEOM(start, years * 12);
    }

    private static boolean isEndOfMonth(LocalDate d) {
        return d.getDayOfMonth() == d.lengthOfMonth();
    }

    private static LocalDate endOfMonth(LocalDate d) {
        return d.withDayOfMonth(d.lengthOfMonth());
    }

    private static double yearFraction(LocalDate d1, LocalDate d2, DayCountConvention convention) {
        if (!d2.isAfter(d1)) return 0.0;

        switch (convention) {
            case ACTUAL_ACTUAL: {
                double sum = 0.0;
                LocalDate start = d1;
                while (start.isBefore(d2)) {
                    LocalDate yEndEx = LocalDate.of(start.getYear(), 12, 31).plusDays(1);
                    LocalDate segEnd = d2.isBefore(yEndEx) ? d2 : yEndEx;
                    long days = ChronoUnit.DAYS.between(start, segEnd);
                    int denom = start.isLeapYear() ? 366 : 365;
                    sum += days / (double) denom;
                    start = segEnd;
                }
                return sum;
            }
            case ACTUAL_365: {
                long days = ChronoUnit.DAYS.between(d1, d2);
                return days / 365.0;
            }
            case ACTUAL_360: {
                long days = ChronoUnit.DAYS.between(d1, d2);
                return days / 360.0;
            }
            case ACTUAL_30E: {
                int y1 = d1.getYear(), m1 = d1.getMonthValue(), dd1 = d1.getDayOfMonth();
                int y2 = d2.getYear(), m2 = d2.getMonthValue(), dd2 = d2.getDayOfMonth();
                int D1 = (dd1 == 31) ? 30 : dd1;
                int D2 = (dd2 == 31) ? 30 : dd2;
                int days360 = (y2 - y1) * 360 + (m2 - m1) * 30 + (D2 - D1);
                return days360 / 360.0;
            }
            default:
                throw new IllegalArgumentException("Unsupported convention: " + convention);
        }
    }

    public int calculateTotalRepaymentPeriods(
            LoanModel loanModel,
            LocalDate startDate,
            LocalDate endDate,
            int daysInYear,
            String interestComputeType
    ) {
        if (endDate == null) {
            endDate = calculateEndDate(startDate, loanModel.getTenorValue(), loanModel.getTenorPeriod().name(), interestComputeType);
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }

        String unit = loanModel.getTenorPeriod().name().toUpperCase();
        String freq = loanModel.getRepaymentFrequency().name().toUpperCase();

        if (isDirectMatch(unit, freq)) {
            return loanModel.getTenorValue();
        }

        Integer directConversion = handleDirectConversions(loanModel, daysInYear, startDate, endDate, interestComputeType);
        if (directConversion != null) {
            return directConversion;
        }

        return calculatePeriodsUsingDays(loanModel, startDate, endDate, daysInYear, interestComputeType);
    }


    private boolean isActualActual(String interestComputeType) {
        return DayCountConvention.ACTUAL_ACTUAL.name().equalsIgnoreCase(interestComputeType);
    }

//    private int calculatePeriodsUsingDays(LoanModel loanModel,
//
//            int tenor, String tenorUnit, LoanRepaymentFrequency frequency,
//                                          LocalDate startDate, LocalDate endDate,
//                                          LoanCustomTenorPeriod customPeriod, int daysInYear,
//                                          String interestComputeType) {

    private int calculatePeriodsUsingDays(LoanModel loanModel,
                                          LocalDate startDate, LocalDate endDate, int daysInYear,
                                          String interestComputeType) {

        int tenorInDays = convertTenorToDays(loanModel.getTenorValue(), loanModel.getTenorPeriod().name(), daysInYear, startDate, endDate, interestComputeType);
        int daysPerPeriod = getRepaymentPeriodInDays(loanModel.getRepaymentFrequency(), loanModel.getCustomTenorDuration(), startDate, interestComputeType, daysInYear);

        if (daysPerPeriod <= 0) {
            throw new IllegalArgumentException("Days per period must be positive");
        }
        return (int) Math.ceil((double) tenorInDays / daysPerPeriod);
    }


    private LocalDate calculateEndDate(LocalDate startDate, int tenor, String tenorUnit, String interestComputeType) {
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


    private boolean isDirectMatch(String unit, String freq) {
        return (freq.equals("DAILY") && unit.equals("DAYS")) ||
                (freq.equals("WEEKLY") && unit.equals("WEEKS")) ||
                (freq.equals("MONTHLY") && unit.equals("MONTHS")) ||
                (freq.equals("QUARTERLY") && unit.equals("QUARTERS")) ||
                (freq.equals("BI_ANNUALLY") && unit.equals("BI_ANNUALLY")) ||
                (freq.equals("ANNUALLY") && unit.equals("YEARS"));
    }


    private Integer handleDirectConversions(LoanModel loanModel, int daysInYear, LocalDate startDate,
                                            LocalDate endDate, String interestComputeType) {


        boolean isCustom = LoanRepaymentFrequency.CUSTOM.name().equalsIgnoreCase(loanModel.getRepaymentFrequency().name());
        if (isCustom) {

        }
        return switch (loanModel.getTenorPeriod().name()) {
            case "YEARS" -> switch (loanModel.getRepaymentFrequency().name().toUpperCase()) {
                case "MONTHLY" -> loanModel.getTenorValue() * MONTHS_IN_YEAR;
                case "QUARTERLY" -> loanModel.getTenorValue() * CommonUtil.QUARTERS_IN_YEAR;
                case "BI_ANNUALLY" -> loanModel.getTenorValue() * CommonUtil.HALFS_IN_YEAR;
                case "WEEKLY" -> loanModel.getTenorValue() * CommonUtil.WEEKS_IN_YEAR;
                case "DAILY" -> DayCountConvention.ACTUAL_ACTUAL.name().equals(interestComputeType)
                        ? loanModel.getTenorValue() * (int) ChronoUnit.DAYS.between(startDate, startDate.plusYears(loanModel.getTenorValue()))
                        : loanModel.getTenorValue() * daysInYear;
                default -> null;
            };
            case "QUARTERS" -> switch (loanModel.getRepaymentFrequency().name().toUpperCase()) {
                case "MONTHLY" -> loanModel.getTenorValue() * 3;
                case "BI_ANNUALLY" -> divideWithRounding(loanModel.getTenorValue(), CommonUtil.HALFS_IN_YEAR);
                case "ANNUALLY" -> divideWithRounding(loanModel.getTenorValue(), CommonUtil.QUARTERS_IN_YEAR);
                default -> null;
            };
            case "MONTHS" -> switch (loanModel.getRepaymentFrequency().name().toUpperCase()) {
                case "QUARTERLY" -> divideWithRounding(loanModel.getTenorValue(), CommonUtil.QUARTERS_IN_YEAR);
                case "BI_ANNUALLY" -> divideWithRounding(loanModel.getTenorValue(), CommonUtil.MONTHS_IN_HALF_YEAR);
                case "ANNUALLY" -> divideWithRounding(loanModel.getTenorValue(), MONTHS_IN_YEAR);
                default -> null;
            };
            case "WEEKS" -> switch (loanModel.getRepaymentFrequency().name().toUpperCase()) {
                case "DAILY" -> loanModel.getTenorValue() * 7;
                case "MONTHLY" -> divideWithRounding(loanModel.getTenorValue() * 7, 30);
                case "QUARTERLY" ->
                        divideWithRounding(loanModel.getTenorValue() * CommonUtil.QUARTERS_IN_YEAR, CommonUtil.WEEKS_IN_YEAR); // (tenor * 4 quarters) / 52 weeks per year
                case "ANNUALLY" -> divideWithRounding(loanModel.getTenorValue(), CommonUtil.WEEKS_IN_YEAR);
                default -> null;
            };
            case "BI_ANNUALLY" -> switch (loanModel.getRepaymentFrequency().name().toUpperCase()) {
                case "MONTHLY" -> loanModel.getTenorValue() * 6;
                case "QUARTERLY" -> loanModel.getTenorValue() * 2;
                case "ANNUALLY" -> divideWithRounding(loanModel.getTenorValue(), 2);
                default -> null;
            };
            default -> null;
        };

    }

    private int divideWithRounding(int dividend, int divisor) {
        if (divisor == 0) {
            throw new IllegalArgumentException("Division by zero");
        }

        BigDecimal result = BigDecimal.valueOf(dividend)
                .divide(BigDecimal.valueOf(divisor), 10, RoundingMode.HALF_UP);

        // For repayment periods, we typically round up to ensure full coverage
        return result.setScale(0, RoundingMode.CEILING).intValue();
    }


//    private int calculateTotalRepaymentPeriods(
//            int tenor,
//            String tenorUnit,
//            LoanRepaymentFrequency frequency,
//            LocalDate startDate,
//            LocalDate endDate,
//            LoanCustomTenorPeriod customPeriod,
//            int years,
//            String interestComputeType
//    ) {
//        String unit = tenorUnit.toUpperCase();
//        String freq = frequency.name();
//        if (freq.equals("DAILY")    && unit.equals("DAYS"))      return tenor;
//        if (freq.equals("WEEKLY")   && unit.equals("WEEKS"))     return tenor;
//        if (freq.equals("MONTHLY")  && unit.equals("MONTHS"))    return tenor;
//        if (freq.equals("QUARTERLY")&& unit.equals("QUARTERS"))  return tenor;
//        if (freq.equals("BI_ANNUALLY")&& unit.equals("BI_ANNUALLY")) return tenor;
//        if (freq.equals("ANNUALLY") && unit.equals("YEARS"))     return tenor;
//
//        if (unit.equals("YEARS") && freq.equals("QUARTERLY")) {
//            return tenor * 4;
//        }
//        if (unit.equals("YEARS") && freq.equals("WEEKLY")) {
//            return tenor * 52;
//        }
//        if (unit.equals("YEARS") && freq.equals("DAILY")) {
//            return tenor * years;
//        }
//        if (unit.equals("QUARTERS") && freq.equals("MONTHLY")) {
//            return tenor * 3;
//        }
//        if (unit.equals("QUARTERS") && freq.equals("ANNUALLY")) {
//            return tenor / 4;
//        }
//        if (unit.equals("MONTHS") && freq.equals("QUARTERLY")) {
//            return tenor / 3;
//        }
//        if (unit.equals("MONTHS") && freq.equals("BI_ANNUALLY")) {
//            return tenor / 6;
//        }
//        if (unit.equals("MONTHS") && freq.equals("ANNUALLY")) {
//            return tenor / 12;
//        }
//        int tenorInDays = convertTenorToDays(tenor, tenorUnit, years, startDate, endDate, interestComputeType);
//        int daysPerPeriod = getRepaymentPeriodInDays(
//                frequency,
//                customPeriod,
//                startDate,
//                interestComputeType,
//                years
//        );
//        return (int) Math.ceil((double) tenorInDays / daysPerPeriod);
//    }


    private int getRepaymentPeriodInDays(
            LoanRepaymentFrequency frequency,
            LoanCustomTenorPeriod customPeriod,
            LocalDate periodStart,
            String interestComputeType,
            int years
    ) {
        String freq = frequency.name().toUpperCase();
        String dcc = interestComputeType.toUpperCase();
        if (dcc.equals(DayCountConvention.ACTUAL_ACTUAL.name())) {
            LocalDate periodEnd = switch (freq) {
                case "DAILY" -> periodStart.plusDays(1);
                case "WEEKLY" -> periodStart.plusWeeks(1);
                case "MONTHLY" -> periodStart.plusMonths(1);
                case "QUARTERLY" -> periodStart.plusMonths(3);
                case "BI_ANNUALLY" -> periodStart.plusMonths(6);
                case "ANNUALLY" -> periodStart.plusYears(1);
                case "CUSTOM" -> switch (customPeriod) {
                    case DAYS -> periodStart.plusDays(1);
                    case WEEKS -> periodStart.plusWeeks(1);
                    case MONTHS -> periodStart.plusMonths(1);
                    case QUARTERS -> periodStart.plusMonths(3);
                    case YEARS -> periodStart.plusYears(1);
                    default -> throw new IllegalArgumentException("Invalid custom period: " + customPeriod);
                };
                default -> throw new IllegalArgumentException("Invalid frequency: " + frequency);
            };
            return (int) ChronoUnit.DAYS.between(periodStart, periodEnd);

        } else {

            int daysInYear = years;
            if ("CUSTOM".equals(freq)) {
                return switch (customPeriod) {
                    case DAYS -> 1;
                    case WEEKS -> 7;
                    case MONTHS -> daysInYear / 12;
                    case QUARTERS -> daysInYear / 4;
                    case YEARS -> daysInYear;
                    default -> throw new IllegalArgumentException("Invalid custom period: " + customPeriod);
                };
            }
            return switch (freq) {
                case "DAILY" -> 1;
                case "WEEKLY" -> 7;
                case "MONTHLY" -> daysInYear / 12;
                case "QUARTERLY" -> daysInYear / 4;
                case "BI_ANNUALLY" -> daysInYear / 2;
                case "ANNUALLY" -> daysInYear;
                default -> throw new IllegalArgumentException("Invalid repayment frequency: " + frequency);
            };
        }
    }

    private int convertTenorToDays(int tenor, String tenorUnit, int daysInYear, LocalDate startDate, LocalDate endDate, String interestComputeType) {
        return switch (tenorUnit.toUpperCase()) {
            case "DAYS" -> tenor;
            case "WEEKS" -> (int) ChronoUnit.DAYS.between(startDate, startDate.plusWeeks(tenor));
            case "MONTHS" -> (int) ChronoUnit.DAYS.between(startDate, startDate.plusMonths(tenor));
            case "QUARTERS" -> tenor * 90;
            case "BI_ANNUALLY" -> tenor * 180;
            case "YEARS" ->
                    DayCountConvention.ACTUAL_ACTUAL.name().equals(interestComputeType) ? (int) ChronoUnit.DAYS.between(startDate, startDate.plusYears(tenor))
                            : tenor * daysInYear;
            default -> throw new IllegalArgumentException("Invalid tenor unit: " + tenorUnit);
        };
    }

    private BigDecimal getDayCountFraction(
            String interestComputeType,
            ProductResponseDto product,
            LocalDate scheduleStartDate,
            LocalDate scheduleEndDate
    ) {
        return switch (DayCountConvention.valueOf(interestComputeType)) {
            case ACTUAL_30E -> BigDecimal.valueOf(360);
            case ACTUAL_365 -> BigDecimal.valueOf(365);
            case ACTUAL_360 -> BigDecimal.valueOf(360);
            case ACTUAL_ACTUAL -> actualActualFraction(scheduleStartDate, scheduleEndDate);
            default -> throw new BadRequestException(
                    "Invalid interest compute type for product "
                            + product.getResponseData().getId()
                            + ": " + interestComputeType
            );
        };
    }

    private BigDecimal calculatePeriodInterest(
            BigDecimal principalBase,
            BigDecimal annualRate,
            String interestComputeType,
            ProductResponseDto product,
            LocalDate startDate,
            List<LocalDate> dueDates,
            List<Integer> effectiveDays,
            int index,
            boolean isActual360,
            LoanModel loanDetails
    ) {
        BigDecimal dayFraction = calculatePeriodDayFraction(
                interestComputeType, product, startDate, dueDates, effectiveDays, index, isActual360, loanDetails);
        return principalBase
                .multiply(annualRate.divide(BigDecimal.valueOf(CommonUtil.maxPercent), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP))
                .multiply(dayFraction);
    }

    private BigDecimal calculatePeriodDayFraction(
            String interestComputeType,
            ProductResponseDto product,
            LocalDate startDate,
            List<LocalDate> dueDates,
            List<Integer> effectiveDays,
            int index,
            boolean isActual360,
            LoanModel loanDetails
    ) {
        LocalDate scheduleStartDate = index == 0 ? startDate : dueDates.get(index - 1);
        int days = effectiveDays.get(index);
        if (loanDetails.getIsMoratoriumReq() && loanDetails.getMoratoriumPeriod().equals("MONTHS")) {
            days = isActual360 ? DAYS_IN_MONTH : effectiveDays.get(index);
        }

        if (DayCountConvention.valueOf(interestComputeType).equals(DayCountConvention.ACTUAL_ACTUAL)) {
            return getDayCountFraction(interestComputeType, product, scheduleStartDate, dueDates.get(index));
        }

        return BigDecimal.valueOf(days)
                .divide(getDayCountFraction(interestComputeType, product, scheduleStartDate, dueDates.get(index)),
                        CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
    }


    private BigDecimal actualActualFraction(LocalDate start, LocalDate end) {
        BigDecimal fraction = BigDecimal.ZERO;
        LocalDate cursor = start;
        while (cursor.isBefore(end)) {
            int year = cursor.getYear();
            LocalDate startOfNextYear = LocalDate.of(year + 1, Month.JANUARY, 1);
            LocalDate subPeriodEnd = end.isBefore(startOfNextYear) ? end : startOfNextYear;
            long daysInSubPeriod = ChronoUnit.DAYS.between(cursor, subPeriodEnd);
            int daysInYear = Year.of(year).length();
            fraction = fraction.add(
                    BigDecimal.valueOf(daysInSubPeriod)
                            .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP));
            cursor = subPeriodEnd;
        }

        return fraction;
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

//    private LocalDate resolveScheduleEndDate(
//            LoanModel loanDetails,
//            ScheduleGenerationContext context,
//            LocalDate tenorAnchorStartDate,
//            int tenor
//    ) {
//        if (context.isModification()) {
//            return loanDetails.getLoanMaturityDate().toLocalDateTime().toLocalDate();
//        }
//
//        return calculateLoanEndDate(tenorAnchorStartDate, tenor, loanDetails.getTenorPeriod().name());
//    }

    private LocalDate resolveScheduleEndDate(
            LoanModel loanDetails,
            ScheduleGenerationContext context,
            LocalDate tenorAnchorStartDate,
            int tenor
    ) {
        if (context.isModification()) {
            LocalDate maturityDate = null;
            if (loanDetails.getLoanMaturityDate() != null) {
                maturityDate = loanDetails.getLoanMaturityDate().toLocalDateTime().toLocalDate();
            }

            if (maturityDate == null || !maturityDate.isAfter(tenorAnchorStartDate)) {
                return calculateLoanEndDate(
                        tenorAnchorStartDate,
                        tenor,
                        loanDetails.getTenorPeriod().name()
                );
            }

            return maturityDate;
        }

        return calculateLoanEndDate(
                tenorAnchorStartDate,
                tenor,
                loanDetails.getTenorPeriod().name()
        );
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
            ResponseEntity<FiscalPeriodResponseDto> responseDto = fiscalPeriodClient.fiscalPeriodByDateCount(requestDto, "Bearer " + token);
            if (responseDto.getStatusCode().value() == 200 && Objects.requireNonNull(responseDto.getBody()).isSuccess()) {
                return responseDto.getBody().getData();
            } else {
                throw new BadRequestException("Error retrieving fiscal period details for Loan Request ID: "
                        + loanDetailDto.getLoanId());
            }

        } catch (Exception e) {
            e.printStackTrace();
            log.error("Error retrieving fiscal period details: " + e.getMessage());
            throw new BadRequestException("Error retrieving fiscal period details for Loan Request ID: "
                    + loanDetailDto.getLoanId());
        }
    }

    /**
     * Preserves day of month when adding periods, handling month-end edge cases.
     * Example: 31st + 1 month → Feb 28th/29th (not March 3rd)
     */
    private LocalDate preserveDayOfMonth(LocalDate date, int targetDay) {
        int maxDay = date.lengthOfMonth();
        int adjustedDay = Math.min(targetDay, maxDay);
        return date.withDayOfMonth(adjustedDay);
    }


    private boolean isNotDueSchedule(LoanRepaymentScheduleModel schedule) {
        LoanRepaymentStatus effectiveStatus = schedule.getPaymentStatus() != null
                ? schedule.getPaymentStatus()
                : schedule.getLoanStatus();
        return LoanRepaymentStatus.NOT_DUE.equals(effectiveStatus);
    }

    private boolean isNotDueSchedule(LoanRepaymentScheduleModel schedule, LocalDate businessDate) {
        if (isNotDueSchedule(schedule)) {
            return true;
        }

        // Older rows may have both status columns unset even though they are future NOT_DUE schedules.
        return schedule.getPaymentStatus() == null
                && schedule.getLoanStatus() == null
                && businessDate != null
                && schedule.getDueDate() != null
                && !schedule.getDueDate().isBefore(businessDate);
    }

    private LocalDate resolveCycleAnchorFromSavedSchedule(
            UUID loanId,
            LoanRepaymentFrequency frequency,
            int customTenor,
            LoanCustomTenorPeriod customUnit
    ) {
        return loanRepaymentScheduleRepository
                .findFirstByLoanIdAndIsDeletedFalseOrderByDueDateAsc(loanId)
                .map(schedule -> {
                    if (schedule.getScheduleStartDate() != null) {
                        return schedule.getScheduleStartDate();
                    }

                    if (schedule.getPeriodsInDay() > 0) {
                        return schedule.getDueDate().minusDays(schedule.getPeriodsInDay());
                    }

                    return derivePreviousCycleDate(schedule.getDueDate(), frequency, customTenor, customUnit);
                })
                .orElse(null);
    }

    private LocalDate derivePreviousCycleDate(
            LocalDate dueDate,
            LoanRepaymentFrequency frequency,
            int customTenor,
            LoanCustomTenorPeriod customUnit
    ) {
        if (dueDate == null || frequency == null) {
            return null;
        }

        return switch (frequency) {
            case DAILY -> dueDate.minusDays(1);
            case WEEKLY -> dueDate.minusWeeks(1);
            case MONTHLY -> dueDate.minusMonths(1);
            case QUARTERLY -> dueDate.minusMonths(3);
            case BI_ANNUALLY -> dueDate.minusMonths(6);
            case ANNUALLY -> dueDate.minusYears(1);
            case CUSTOM -> switch (customUnit) {
                case DAYS -> dueDate.minusDays(customTenor);
                case WEEKS -> dueDate.minusWeeks(customTenor);
                case MONTHS -> dueDate.minusMonths(customTenor);
                case YEARS -> dueDate.minusYears(customTenor);
                default -> null;
            };
        };
    }

    private boolean hasTenorChangeForModification(LoanModel existingLoan, RepaymentScheduleRequestDto request) {
        if (existingLoan == null || request == null) {
            return false;
        }

        return existingLoan.getTenorValue() != request.getTenorValue()
                || !Objects.equals(existingLoan.getTenorPeriod(), request.getTenorPeriod())
                || !Objects.equals(existingLoan.getCustomTenor(), request.getCustomTenor())
                || !Objects.equals(existingLoan.getCustomTenorDuration(), request.getCustomTenorDuration());
    }

    /**
     * Calculates the next scheduled due date for loan modification based on the original cycle.
     * Maintains the original repayment pattern by finding the next cycle-aligned date.
     *
     * @param currentDate The modification date (current business date)
     * @param cycleAnchor The original repayment start date (cycle anchor)
     * @param frequency   The repayment frequency
     * @param loanEndDate The loan maturity date
     * @param customTenor The custom repayment interval (used only when frequency is CUSTOM)
     * @param customUnit  The custom repayment period unit (used only when frequency is CUSTOM)
     * @return The next scheduled due date maintaining the original cycle
     */
    private LocalDate calculateNextScheduledDueDate(
            LocalDate currentDate,
            LocalDate cycleAnchor,
            LoanRepaymentFrequency frequency,
            LocalDate loanEndDate,
            int customTenor,
            LoanCustomTenorPeriod customUnit
    ) {


        // Modification before first repayment: next due date is the cycle anchor itself
        if (currentDate.isBefore(cycleAnchor)) {
            return cycleAnchor.isAfter(loanEndDate) ? loanEndDate : cycleAnchor;
        }

        // Edge case: modification on exact cycle date — advance one period
        if (currentDate.equals(cycleAnchor)) {
            LocalDate nextCycle;
            if (frequency == LoanRepaymentFrequency.CUSTOM) {
                nextCycle = nextDateCalendarEOM(cycleAnchor, customUnit, customTenor);
            } else {
                nextCycle = calculateDueDate(
                        loanEndDate, cycleAnchor, frequency.name(), 1, 1, null, false
                );
            }
            return nextCycle.isAfter(loanEndDate) ? loanEndDate : nextCycle;
        }

        // Find the last complete cycle date before current date
        LocalDate tempDate = cycleAnchor;

        while (tempDate.isBefore(currentDate)) {
            LocalDate nextDate = switch (frequency) {
                case DAILY -> tempDate.plusDays(1);
                case WEEKLY -> tempDate.plusWeeks(1);
                case MONTHLY -> preserveDayOfMonth(tempDate.plusMonths(1), cycleAnchor.getDayOfMonth());
                case QUARTERLY -> preserveDayOfMonth(tempDate.plusMonths(3), cycleAnchor.getDayOfMonth());
                case BI_ANNUALLY -> preserveDayOfMonth(tempDate.plusMonths(6), cycleAnchor.getDayOfMonth());
                case ANNUALLY -> preserveDayOfMonth(tempDate.plusYears(1), cycleAnchor.getDayOfMonth());
                case CUSTOM -> nextDateCalendarEOM(tempDate, customUnit, customTenor);
            };

            if (nextDate.isAfter(currentDate)) {
                break;
            }

            tempDate = nextDate;
        }

        // Calculate next scheduled date (one period after last complete cycle)
        LocalDate nextScheduled = switch (frequency) {
            case DAILY -> tempDate.plusDays(1);
            case WEEKLY -> tempDate.plusWeeks(1);
            case MONTHLY -> preserveDayOfMonth(tempDate.plusMonths(1), cycleAnchor.getDayOfMonth());
            case QUARTERLY -> preserveDayOfMonth(tempDate.plusMonths(3), cycleAnchor.getDayOfMonth());
            case BI_ANNUALLY -> preserveDayOfMonth(tempDate.plusMonths(6), cycleAnchor.getDayOfMonth());
            case ANNUALLY -> preserveDayOfMonth(tempDate.plusYears(1), cycleAnchor.getDayOfMonth());
            case CUSTOM -> nextDateCalendarEOM(tempDate, customUnit, customTenor);
        };

        // Ensure we don't exceed loan maturity
        return nextScheduled.isAfter(loanEndDate) ? loanEndDate : nextScheduled;
    }

    /**
     * Context for schedule generation containing modification-specific details.
     * Encapsulates partial period information without polluting method signatures.
     */
    private static class ScheduleGenerationContext {
        private final boolean isModification;
        private final boolean isBackdatedStart;
        private final LocalDate tenorAnchorStartDate;
        private final LocalDate firstDueDate;
        private final Integer partialPeriodDays;
        private final List<LocalDate> fixedDueDates;
        private final List<LocalDate> fixedScheduleStartDates;
        private final List<Integer> fixedPeriodDays;

        // Constructor for normal loans
        public ScheduleGenerationContext() {
            this.isModification = false;
            this.isBackdatedStart = false;
            this.tenorAnchorStartDate = null;
            this.firstDueDate = null;
            this.partialPeriodDays = null;
            this.fixedDueDates = null;
            this.fixedScheduleStartDates = null;
            this.fixedPeriodDays = null;
        }

        // Constructor for loan modifications
        public ScheduleGenerationContext(LocalDate firstDueDate, Integer partialDays) {
            this.isModification = true;
            this.isBackdatedStart = false;
            this.tenorAnchorStartDate = null;
            this.firstDueDate = firstDueDate;
            this.partialPeriodDays = partialDays;
            this.fixedDueDates = null;
            this.fixedScheduleStartDates = null;
            this.fixedPeriodDays = null;
        }

        private ScheduleGenerationContext(LocalDate tenorAnchorStartDate) {
            this.isModification = false;
            this.isBackdatedStart = true;
            this.tenorAnchorStartDate = tenorAnchorStartDate;
            this.firstDueDate = null;
            this.partialPeriodDays = null;
            this.fixedDueDates = null;
            this.fixedScheduleStartDates = null;
            this.fixedPeriodDays = null;
        }

        private ScheduleGenerationContext(
                List<LocalDate> fixedDueDates,
                List<LocalDate> fixedScheduleStartDates,
                List<Integer> fixedPeriodDays
        ) {
            this.isModification = false;
            this.isBackdatedStart = false;
            this.tenorAnchorStartDate = null;
            this.firstDueDate = null;
            this.partialPeriodDays = null;
            this.fixedDueDates = List.copyOf(fixedDueDates);
            this.fixedScheduleStartDates = List.copyOf(fixedScheduleStartDates);
            this.fixedPeriodDays = List.copyOf(fixedPeriodDays);
        }

        public static ScheduleGenerationContext forBackdatedStart(LocalDate tenorAnchorStartDate) {
            return new ScheduleGenerationContext(tenorAnchorStartDate);
        }

        public static ScheduleGenerationContext fromFutureSchedules(
                List<LoanRepaymentScheduleModel> futureSchedules,
                LocalDate businessDate
        ) {
            List<LoanRepaymentScheduleModel> sorted = futureSchedules.stream()
                    .sorted(Comparator.comparing(LoanRepaymentScheduleModel::getDueDate))
                    .toList();

            List<LocalDate> dueDates = new ArrayList<>(sorted.size());
            List<LocalDate> scheduleStartDates = new ArrayList<>(sorted.size());
            List<Integer> periodDays = new ArrayList<>(sorted.size());

            for (int i = 0; i < sorted.size(); i++) {
                LoanRepaymentScheduleModel schedule = sorted.get(i);
                dueDates.add(schedule.getDueDate());

                LocalDate periodStart = schedule.getScheduleStartDate();
                if (periodStart == null && i > 0) {
                    periodStart = sorted.get(i - 1).getDueDate();
                } else if (periodStart == null) {
                    periodStart = businessDate;
                }
                scheduleStartDates.add(periodStart);

                int days = schedule.getPeriodsInDay() > 0
                        ? schedule.getPeriodsInDay()
                        : (int) ChronoUnit.DAYS.between(periodStart, schedule.getDueDate());
                periodDays.add(Math.max(days, 1));
            }

            return new ScheduleGenerationContext(dueDates, scheduleStartDates, periodDays);
        }

        public boolean isModification() {
            return isModification;
        }

        public LocalDate getFirstDueDate() {
            return firstDueDate;
        }

        public boolean isBackdatedStart() {
            return isBackdatedStart;
        }

        public LocalDate getTenorAnchorStartDate(LocalDate defaultStartDate) {
            return isBackdatedStart && tenorAnchorStartDate != null ? tenorAnchorStartDate : defaultStartDate;
        }

        public Integer getPartialPeriodDays() {
            return partialPeriodDays;
        }

        public boolean hasPartialPeriod() {
            return isModification && partialPeriodDays != null && partialPeriodDays > 0;
        }

        public boolean hasFixedDueDates() {
            return fixedDueDates != null && !fixedDueDates.isEmpty();
        }

        public List<LocalDate> getFixedDueDates() {
            return fixedDueDates;
        }

        public List<LocalDate> getFixedScheduleStartDates() {
            return fixedScheduleStartDates;
        }

        public List<Integer> getFixedPeriodDays() {
            return fixedPeriodDays;
        }
    }


}

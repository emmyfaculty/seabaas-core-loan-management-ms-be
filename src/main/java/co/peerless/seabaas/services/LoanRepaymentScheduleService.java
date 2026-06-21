package co.peerless.seabaas.services;

import co.peerless.seabaas.client.audit.AuditLogPublisherService;
import co.peerless.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import co.peerless.seabaas.client.user.UserProfileDto;
import co.peerless.seabaas.dto.AuditMetaInfoDto;
import co.peerless.seabaas.dto.EffectiveLoanDetailsDto;
import co.peerless.seabaas.dto.LoanInterestRateDto;
import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.LoanRepaymentScheduleDto;
import co.peerless.seabaas.dto.LoanTermsDto;
import co.peerless.seabaas.dto.ProductResponseDto;
import co.peerless.seabaas.dto.RepaymentDateDto;
import co.peerless.seabaas.dto.request.RepaymentScheduleRequestDto;
import co.peerless.seabaas.dto.request.RequestReviewDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.LoanRepaymentScheduleResponseDto;
import co.peerless.seabaas.dto.response.ResponseBodyWrapperDto;
import co.peerless.seabaas.dto.response.ResponseStatusDto;
import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.DayCountConvention;
import co.peerless.seabaas.enums.InterestManagementType;
import co.peerless.seabaas.enums.InterestValueEffectiveDateEnum;
import co.peerless.seabaas.enums.LoanActivityState;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanRequestReview;
import co.peerless.seabaas.enums.LoanRequestType;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.MoratoriumTypeEnum;
import co.peerless.seabaas.enums.RequestStatusEnum;
import co.peerless.seabaas.exceptions.BadRequestException;
import co.peerless.seabaas.exceptions.ExcelProcessingException;
import co.peerless.seabaas.exceptions.LoanLiquidationException;
import co.peerless.seabaas.exceptions.NotFoundException;
import co.peerless.seabaas.model.lms.InterestRateHistoryModel;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.model.lms.LoanRequestModel;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import co.peerless.seabaas.model.lms.ProductModel;
import co.peerless.seabaas.repository.lms.InterestRateHistoryRepository;
import co.peerless.seabaas.repository.lms.LoanActivityRepository;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.repository.lms.LoanRepository;
import co.peerless.seabaas.repository.lms.LoanRequestRepository;
import co.peerless.seabaas.repository.lms.LoanTranchRepository;
import co.peerless.seabaas.repository.lms.ProductRepository;
import co.peerless.seabaas.util.CommonUtil;
import co.peerless.seabaas.util.ExcelProcessingUtil;
import co.peerless.seabaas.util.SystemsAuditUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.temporal.ChronoUnit;
import java.time.Year;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_MONTH;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_WEEK;
import static co.peerless.seabaas.util.CommonUtil.DAYS_IN_YEAR;
import static co.peerless.seabaas.util.CommonUtil.DAY_VALUE;
import static co.peerless.seabaas.util.CommonUtil.DECIMAL_RESOLUTION;
import static co.peerless.seabaas.util.CommonUtil.MONTHS_IN_QUARTER;
import static co.peerless.seabaas.util.CommonUtil.MONTHS_IN_YEAR;
import static co.peerless.seabaas.util.CommonUtil.WEEKS_IN_YEAR;
import static co.peerless.seabaas.util.CommonUtil.convertLoanTenorToRepaymentFrequencyPeriod;
import static co.peerless.seabaas.util.CommonUtil.getLocalDate;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;
import static co.peerless.seabaas.util.CommonUtil.safeDecimal;
import static co.peerless.seabaas.util.DateTimeUtil.getCurrentTimestamp;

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
    private final static Logger log = LoggerFactory.getLogger(LoanRepaymentScheduleService.class);
//    @Autowired
//    private LoggerUtil log;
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
    Map<String, String> changedFields = new HashMap<>();
    private final RetrieveProductCreditFactoryDetails retrieveProductCreditFactoryDetails;
    private final CamsService camsService;
    private final ProductRepository productRepository;



    @Autowired
    public LoanRepaymentScheduleService(LoanRepository loanRepository,
                                        RetrieveProductCreditFactoryDetails productDetails,
                                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil,
                                        AuditLogPublisherService auditLogPublisherService, LoanRequestRepository loanRequestRepository,
                                        LoanTranchRepository loanTranchRepository,
                                        LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, ModelMapper modelMapper,
                                        CommonUtil commonUtil, InterestRateHistoryRepository interestRateHistoryRepository,
                                        RetrieveProductCreditFactoryDetails retrieveProductCreditFactoryDetails,
                                        CamsService camsService, ProductRepository productRepository) {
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
        this.camsService = camsService;
        this.productRepository = productRepository;
    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(UUID loanId,
            Boolean isLoanRequest,
            Boolean isLoanModification, Boolean isPartialLiquidation, Boolean moveAccrualsToNewSchedule) {

        Optional<LoanModel> loanOptional = Optional.empty();
        Optional<LoanRequestModel> reqOptional = Optional.empty();

        if (isLoanRequest) {
            log.info("Loan Request ID: {}", loanId);
            reqOptional = Optional.of(loanRequestRepository.findById(loanId))
                    .orElseThrow(() -> new BadRequestException("Loan request not found"));
        } else {
            log.info("Loan ID: {}", loanId);
            loanOptional = Optional.of(loanRepository.findById(loanId))
                    .orElseThrow(() -> new BadRequestException("Loan not found"));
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
            // This is to check if any loan term was modified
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
            Boolean isLoanRequest, Boolean isLoanModification, Boolean isPartialLiquidation,
            Boolean moveAccrualsToNewSchedule,
            BigDecimal totalDisbursedAmount) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
        LocalDate startDate = LocalDate.now();
        if (loanDetails.getInterestValueScheduledDate() != null && loanDetails.getInterestValueEffectiveDate()
                .equals(InterestValueEffectiveDateEnum.SCHEDULED_DATE)) {
            startDate = LocalDate.from(loanDetails.getInterestValueScheduledDate().toLocalDateTime());
        }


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
                        new BigDecimal(repaymentDateDto.getRemainTenure()), DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
            } else {

                if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_only)) {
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
                                    DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

                } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Interest_only)) {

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
                                    DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

                } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest))  {
                    periodicRepaymentAmount = outstandingPrincipal
                            .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()
                                    * Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                            repaymentDateDto.getRemainTenure())))
                            .divide(BigDecimal
                                    .valueOf(
                                            Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                                    repaymentDateDto.getRemainTenure()) - 1),
                                    DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                } else {
                    log.info("No Moratorium");
                    periodicRepaymentAmount = outstandingPrincipal
                            .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()
                                    * Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                            repaymentDateDto.getRemainTenure())))
                            .divide(BigDecimal
                                    .valueOf(
                                            Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                                    repaymentDateDto.getRemainTenure()) - 1),
                                    DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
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
                            installmentInterest = outstandingPrincipal
                                    .multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                            installmentPrincipal = BigDecimal.ZERO;
                            thisRepaymentAmount = installmentInterest;
                        } else {
                            installmentInterest = outstandingPrincipal
                                    .multiply(effectiveInterestRatePerPeriod.getPeriodRate());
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
                            installmentInterest = outstandingPrincipal
                                    .multiply(effectiveInterestRatePerPeriod.getPeriodRate());
                            installmentPrincipal = periodicRepaymentAmount.subtract(installmentInterest);
                            outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                            thisRepaymentAmount = periodicRepaymentAmount;
                        }

                    } else {
                        log.info("No Moratorium");
                        installmentInterest = outstandingPrincipal
                                .multiply(effectiveInterestRatePerPeriod.getPeriodRate());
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
                LoanRepaymentStatus moratoriumStatus = (Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
                        && i < repaymentDateDto.getMoratoriumTenure())
                        ? LoanRepaymentStatus.PAYMENT_HOLIDAY
                        : LoanRepaymentStatus.NOT_DUE;
                nextLoanSchedule.setPaymentStatus(moratoriumStatus);
                nextLoanSchedule.setLoanStatus(moratoriumStatus);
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

            if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_only)) {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()),
                        DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

                BigDecimal totalMoratoriumInterest  = totalInterestOnLoan.multiply(BigDecimal.valueOf(loanDetails.getTenorValue()));
                installmentInterest = totalMoratoriumInterest.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

            } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Interest_only)) {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
                checkMoratorium(repaymentDateDto);
                BigDecimal totalMoratoriumInterest  = totalInterestOnLoan.multiply(BigDecimal.valueOf(loanDetails.getTenorValue()));
                installmentInterest = totalMoratoriumInterest.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()),
                        DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

            } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest)) {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()), DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
                BigDecimal totalMoratoriumInterest  = totalInterestOnLoan.multiply(BigDecimal.valueOf(loanDetails.getTenorValue()));
                installmentInterest = totalMoratoriumInterest.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()), DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
            } else {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), DECIMAL_RESOLUTION,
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
                        nextLoanSchedule.setInterest(roundBigDecimalAmount(installmentInterest));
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
                    if (i < (repaymentDateDto.getMoratoriumTenure())) {
                        nextLoanSchedule.setPrincipal(BigDecimal.ZERO);
                        nextLoanSchedule.setInterest(BigDecimal.ZERO);
                        nextLoanSchedule
                                .setTotalAmount(BigDecimal.ZERO);
                        // set opening principal balance before repayment.
                        nextLoanSchedule
                                .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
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

                } else {
                    nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                    nextLoanSchedule.setInterest(roundBigDecimalAmount(installmentInterest));
                    nextLoanSchedule
                                .setTotalAmount(roundBigDecimalAmount(installmentPrincipal.add(installmentInterest)));
                    nextLoanSchedule
                    .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                    outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                    // set balance principal after repayment.
                    nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));
                }

                nextLoanSchedule.setDueDate(dueDate);
                nextLoanSchedule.setScheduleStartDate(scheduleStartDate);
                nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));
                LoanRepaymentStatus moratoriumStatus = (Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
                        && i < repaymentDateDto.getMoratoriumTenure())
                        ? LoanRepaymentStatus.PAYMENT_HOLIDAY
                        : LoanRepaymentStatus.NOT_DUE;
                nextLoanSchedule.setPaymentStatus(moratoriumStatus);
                nextLoanSchedule.setLoanStatus(moratoriumStatus);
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
                            BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), DECIMAL_RESOLUTION,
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
                            BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), DECIMAL_RESOLUTION,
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
                LoanRepaymentStatus moratoriumStatus = (Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())
                        && i < repaymentDateDto.getMoratoriumTenure())
                        ? LoanRepaymentStatus.PAYMENT_HOLIDAY
                        : LoanRepaymentStatus.NOT_DUE;
                nextLoanSchedule.setPaymentStatus(moratoriumStatus);
                nextLoanSchedule.setLoanStatus(moratoriumStatus);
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

            return adjustLoanSchedulePrincipal(finalLoanSchedule, loanDetails.getPrincipal());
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

        return adjustLoanSchedulePrincipal(finalLoanSchedule, loanDetails.getPrincipal());
    }


    public LoanRepaymentScheduleDto[] adjustLoanSchedulePrincipal(
            LoanRepaymentScheduleDto[] finalLoanSchedule,
            BigDecimal loanPrincipal) {

        if (finalLoanSchedule == null || finalLoanSchedule.length == 0 || loanPrincipal == null) {
            return finalLoanSchedule;
        }

        BigDecimal totalPrincipal = Arrays.stream(finalLoanSchedule)
                .map(LoanRepaymentScheduleDto::getPrincipal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);


        if (totalPrincipal.compareTo(loanPrincipal) != 0) {
            BigDecimal difference = loanPrincipal.subtract(totalPrincipal);

            LoanRepaymentScheduleDto lastItem = finalLoanSchedule[finalLoanSchedule.length - 1];
            BigDecimal originalPrincipal = lastItem.getPrincipal() != null
                    ? lastItem.getPrincipal()
                    : BigDecimal.ZERO;

            BigDecimal originalTotalAmount = lastItem.getTotalAmount() != null
                    ? lastItem.getTotalAmount()
                    : BigDecimal.ZERO;

            lastItem.setPrincipal(originalPrincipal.add(difference));
            lastItem.setTotalAmount(originalTotalAmount.add(difference));
        }

        return finalLoanSchedule;
    }

    private void checkMoratorium(RepaymentDateDto repaymentDateDto) {
        if (repaymentDateDto.getRemainTenure() >= repaymentDateDto.getMoratoriumTenure()) {
            throw new BadRequestException(
                    "Invalid moratorium: Remaining tenure must be greater than moratorium tenure."
            );
        }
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
                    } else {
                        startDate = LocalDate.now().plusDays(moratoriumTenor);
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
                    } else {
                        startDate = LocalDate.now().plusWeeks(moratoriumTenor);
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
                    } else {
                        startDate = LocalDate.now().plusMonths(moratoriumTenor);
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

    /////////////////////////////////////////////////////////////

    public static EffectiveLoanDetailsDto getEffectiveLoanDetails(LoanModel loanDetails, Boolean isPartialLiquidation,
            Boolean isLoanModification) {
//        LoggerUtil log = SpringContext.getBean(LoggerUtil.class);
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
            return interestRate.divide(denominator, DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        }

        return BigDecimal.ZERO;
    }

    public static int getGracePeriodInDays(ProductResponseDto productResponseDto) {
//        LoggerUtil log = SpringContext.getBean(LoggerUtil.class);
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
        LocalDate businessDate = CommonUtil.businessDate(camsService);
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

            if (loanRepaymentScheduleModel.getPaymentStatus() != null && List.of(LoanRepaymentStatus.PARTIALLY_PAID, LoanRepaymentStatus.LATE,  LoanRepaymentStatus.DUE, LoanRepaymentStatus.GRACE, LoanRepaymentStatus.PAST_DUE, LoanRepaymentStatus.NOT_PAID)
                    .contains(loanRepaymentScheduleModel.getPaymentStatus())) {
                totalPastDueObligationAmount = totalPastDueObligationAmount
                        .add(getTotalAmountOfPastDueObligation(loanRepaymentScheduleModel));

            }

            LoanRepaymentScheduleDto loanRepaymentScheduleDto = new LoanRepaymentScheduleDto();
            loanRepaymentScheduleDto.setDueDate(loanRepaymentScheduleModel.getDueDate());
            loanRepaymentScheduleDto.setPenaltyPaid(safeDecimal(loanRepaymentScheduleModel.getPenaltyPaid()));
            loanRepaymentScheduleDto.setTotalAmount(loanRepaymentScheduleModel.getTotalAmount());
            loanRepaymentScheduleDto.setPrincipal(loanRepaymentScheduleModel.getPrincipal());
            loanRepaymentScheduleDto.setInterest(loanRepaymentScheduleModel.getInterest());
            loanRepaymentScheduleDto.setInterestPaid(safeDecimal(loanRepaymentScheduleModel.getInterestPaid()));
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
            loanRepaymentScheduleDto.setDateFullyPaid(loanRepaymentScheduleModel.getDateFullyPaid());
            loanRepaymentScheduleDto.setOpeningPrincialBalance(loanRepaymentScheduleModel.getOpeningPrincipalBalance());
            loanRepaymentScheduleDto.setClosingPrincipalBalance(loanRepaymentScheduleModel.getOutstandingPrincipalBalance());
            loanRepaymentScheduleDto.setLoanStatus(loanRepaymentScheduleModel.getLoanStatus());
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
            BigDecimal roundedOutstandingInterestBalance = roundBigDecimalAmount(outStandingInterestBalance);
            BigDecimal roundedOutstandingPenaltyBalance = roundBigDecimalAmount(outStandingPenaltyBalance);
            loanRepaymentScheduleDto.setOutstandingFeesBalance(outStandingFeesBalance);
            boolean isPastMaturity = loan.getLoanMaturityDate() != null
                    && loanRepaymentScheduleDto.getGracePeriod().isBefore(businessDate);

            boolean isNotPaid = loanRepaymentScheduleModel.getPaymentStatus() != null && !List.of(LoanRepaymentStatus.PAID, LoanRepaymentStatus.FULL_LIQUIDATION).contains(loanRepaymentScheduleModel.getPaymentStatus());


            if (isPastMaturity && isNotPaid) {
                // These balances are already net of paid amounts; subtracting paid values again
                // produces negative row balances after partial liquidation updates.
                loanRepaymentScheduleDto.setOutstandingInterestBalance(roundedOutstandingInterestBalance);
                loanRepaymentScheduleDto.setOutstandingPenaltyBalance(roundedOutstandingPenaltyBalance);
                loanRepaymentScheduleDto.setOutstandingPrincialBalance(
                        safeDecimal(loanRepaymentScheduleModel.getOutstandingPrincipalBalance())
                );
            }else {
                loanRepaymentScheduleDto.setOutstandingInterestBalance(BigDecimal.ZERO);
                loanRepaymentScheduleDto.setOutstandingPenaltyBalance(BigDecimal.ZERO);
                loanRepaymentScheduleDto.setOutstandingPrincialBalance(BigDecimal.ZERO);
            }
            loanRepaymentScheduleDto.setDeferredInterest(loanRepaymentScheduleModel.getDeferredInterest());
            loanRepaymentScheduleDto.setPeriodsInDay(loanRepaymentScheduleModel.getPeriodsInDay());
            if(loan.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE) &&  loan.getIsMoratoriumReq()
                    && loanRepaymentScheduleDto.getPrincipal() != null && loanRepaymentScheduleDto.getPrincipal().compareTo(BigDecimal.ZERO) == 0) {
                loanRepaymentScheduleDto.setTotalOutstandingBalance(loanRepaymentScheduleModel.getOutstandingPrincipalBalance());
            } else {
                loanRepaymentScheduleDto.setTotalOutstandingBalance(
                        safeDecimal(loanRepaymentScheduleModel.getOutstandingPrincipalBalance()).add(outStandingFeesBalance)
                                .add(roundedOutstandingInterestBalance).add(roundedOutstandingPenaltyBalance));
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
            loanRepaymentScheduleModel.setScheduleStartDate(LoanRepaymentScheduleDto.getScheduleStartDate());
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


    @Transactional
    public void recalculateInterestForExistingSchedule(LoanModel loan, BigDecimal previousInterestRate) {
        // Ensure we are using the loan’s current (new) interest rate
        if (loan.getInterestRate() == null) {
            throw new BadRequestException("Loan interest rate is null; cannot recalculate interest.");
        }

        if (previousInterestRate == null) {
            throw new BadRequestException("Previous interest rate is null; cannot recalculate interest.");
        }

        if (previousInterestRate.compareTo(loan.getInterestRate()) == 0) {
            log.info("Interest rate unchanged for loan {}. Skipping interest-only recalculation.",
                    loan.getLoanAccount());
            return;
        }

        processRepaymentSchedule(loan, previousInterestRate, loan.getInterestRate());  // reuse your existing logic
    }

    private void processRepaymentSchedule(LoanModel loan, BigDecimal previousInterestRate,
                                          BigDecimal newInterestRate) {
        EocDateChangeResponse.Value businessData = camsService.eocDate();
        if (businessData == null || businessData.getDate() == null) {
            throw new BadRequestException("Error retrieving business date");
        }
        processRepaymentSchedule(loan, previousInterestRate, newInterestRate,
                LocalDate.parse(businessData.getDate()));
    }

    private void processRepaymentSchedule(LoanModel loan, BigDecimal previousInterestRate,
                                          BigDecimal newInterestRate, LocalDate businessDate) {
        int page = 0;
        int pageSize = 100;
        Page<LoanRepaymentScheduleModel> schedulesPage;
        LocalDate recalculationStartDate = businessDate;
        ProductResponseDto product = productDetails.retrieveProductDetails(loan.getProductId());
        List<LoanRepaymentScheduleModel> schedulesToUpdate = new ArrayList<>();

        do {
            // Fetch schedules in paginated batches
            schedulesPage = loanRepaymentScheduleRepository.findUnpaidSchedulesByLoanIdPaged(
                    loan.getLoanId(), recalculationStartDate, PageRequest.of(page, pageSize)
            );

            List<LoanRepaymentScheduleModel> pageSchedules = schedulesPage.getContent();

            log.info("{} schedules selected for recalculation for loan account: {}",
                    pageSchedules.size(), loan.getLoanAccount());
            schedulesToUpdate.addAll(pageSchedules);
            page++;
        } while (!schedulesPage.isLast());

        if (schedulesToUpdate.isEmpty()) {
            log.info("No schedules to update for loan account: {}", loan.getLoanAccount());
            return;
        }

        recalculateSchedulesByPattern(
                schedulesToUpdate,
                previousInterestRate,
                newInterestRate,
                loan,
                product,
                businessDate
        );
    }

    private void recalculateSchedulesByPattern(List<LoanRepaymentScheduleModel> schedules,
                                               BigDecimal previousInterestRatePct,
                                               BigDecimal newInterestRatePct,
                                               LoanModel loan,
                                               ProductResponseDto product,
                                               LocalDate recalculationStartDate) {
        switch (loan.getRepaymentPattern()) {
            case REDUCING_BALANCE -> updateSchedulesReducingBalance(
                    schedules, previousInterestRatePct, newInterestRatePct, loan, product, recalculationStartDate);
            case EQUAL_PRINCIPAL -> updateSchedulesEqualPrincipal(
                    schedules, previousInterestRatePct, newInterestRatePct, loan, product, recalculationStartDate);
            case FIXED -> updateSchedulesFixed(
                    schedules, previousInterestRatePct, newInterestRatePct, loan, product, recalculationStartDate);
            case BULLET -> updateSchedulesBullet(
                    schedules, previousInterestRatePct, newInterestRatePct, loan, product, recalculationStartDate);
            default -> updateSchedulesInterestOnly(
                    schedules, previousInterestRatePct, newInterestRatePct, loan, product, recalculationStartDate, true);
        }
    }

    private void updateSchedulesInterestOnly(List<LoanRepaymentScheduleModel> schedules,
                                             BigDecimal previousInterestRatePct,
                                             BigDecimal newInterestRatePct,
                                             LoanModel loan,
                                             ProductResponseDto product,
                                             LocalDate recalculationStartDate,
                                             boolean recalculateFirstSchedulePeriod) {
        List<LoanRepaymentScheduleModel> newSchedules = new ArrayList<>();

        BigDecimal newRate = newInterestRatePct
                .divide(BigDecimal.valueOf(100), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        String interestComputeType = (String) computeDays.get("computeType");

        log.info("Recalculating interest for loan {} using product day-count {} (oldRate={}%, newRate={}%)",
                loan.getLoanAccount(), interestComputeType, previousInterestRatePct, newInterestRatePct);

        for (int i = 0; i < schedules.size(); i++) {
            LoanRepaymentScheduleModel schedule = schedules.get(i);

            // Soft-delete old schedule row
            schedule.setDeleted(true);
            log.info("Marked Schedule ID: {} as deleted before interest-only recalculation", schedule.getId());

            BigDecimal oldInterest = defaultZero(schedule.getInterest());
            BigDecimal principal = defaultZero(schedule.getPrincipal());
            LocalDate previousDueDate = i > 0 ? schedules.get(i - 1).getDueDate() : null;
            LocalDate scheduleStartDate = deriveScheduleStartDate(schedule, previousDueDate);

            if (recalculateFirstSchedulePeriod && i == 0) {
                scheduleStartDate = recalculationStartDate;
            }

            int effectivePeriodDays = Math.max(0, (int) ChronoUnit.DAYS.between(scheduleStartDate, schedule.getDueDate()));
            BigDecimal dayFraction = calculateDayFraction(interestComputeType, product, scheduleStartDate, schedule.getDueDate(), effectivePeriodDays);
            BigDecimal interestBase = determineInterestBase(schedule, loan);

            BigDecimal newInterest = interestBase
                    .multiply(newRate)
                    .multiply(dayFraction)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            // New total = principal + new interest
            BigDecimal newTotalAmount = principal.add(newInterest)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            // Build the replacement schedule row
            LoanRepaymentScheduleModel newSchedule =
                    createNewSchedule(schedule, roundBigDecimalAmount(newTotalAmount), roundBigDecimalAmount(newInterest));

            newSchedule.setScheduleStartDate(scheduleStartDate);
            if (recalculateFirstSchedulePeriod && i == 0) {
                newSchedule.setPeriodsInDay(effectivePeriodDays);
                log.info("Recalculated first schedule period days for schedule ID {} to {} using change date {} and due date {}",
                        schedule.getId(), effectivePeriodDays, recalculationStartDate, schedule.getDueDate());
            }

            log.info("New schedule for ID {} -> Principal: {}, Interest base: {}, Old Interest: {}, New Interest: {}, New Total: {}",
                    schedule.getId(), principal, interestBase, oldInterest, newInterest, newTotalAmount);

            newSchedules.add(newSchedule);
        }

        loanRepaymentScheduleRepository.saveAll(schedules);      // persist deleted flags
        loanRepaymentScheduleRepository.saveAll(newSchedules);   // persist new rows

        log.info("Successfully saved {} new schedules (interest-only) for loan {}.",
                newSchedules.size(), loan.getLoanAccount());
    }

    private void updateSchedulesReducingBalance(List<LoanRepaymentScheduleModel> schedules,
                                                BigDecimal previousInterestRatePct,
                                                BigDecimal newInterestRatePct,
                                                LoanModel loan,
                                                ProductResponseDto product,
                                                LocalDate recalculationStartDate) {
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        BigDecimal ratePerAnnum = newInterestRatePct
                .divide(BigDecimal.valueOf(100), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        int interval = loan.getRepaymentFrequency() == LoanRepaymentFrequency.CUSTOM ? defaultCustomInterval(loan) : 1;
        int repaymentPeriods = schedules.size();
        int freqPerYear = calculateFrequencyPerYear(loan.getRepaymentFrequency(), loan.getCustomTenorDuration(), interval, daysInYear);
        BigDecimal openingBalance = determineOpeningBalanceForRecalculation(schedules.get(0), loan);
        BigDecimal ratePerPeriod = ratePerAnnum
                .divide(BigDecimal.valueOf(freqPerYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        BigDecimal emi;
        if (ratePerPeriod.compareTo(BigDecimal.ZERO) == 0) {
            emi = openingBalance.divide(BigDecimal.valueOf(repaymentPeriods), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        } else {
            BigDecimal onePlusRate = BigDecimal.ONE.add(ratePerPeriod);
            BigDecimal onePlusRatePowerN = onePlusRate.pow(repaymentPeriods);
            emi = openingBalance
                    .multiply(ratePerPeriod)
                    .multiply(onePlusRatePowerN)
                    .divide(onePlusRatePowerN.subtract(BigDecimal.ONE), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        }

        BigDecimal amortizationBalance = openingBalance;
        List<LoanRepaymentScheduleModel> newSchedules = new ArrayList<>();

        log.info("Recalculating reducing-balance schedules for loan {} using V1-style EMI flow (oldRate={}%, newRate={}%)",
                loan.getLoanAccount(), previousInterestRatePct, newInterestRatePct);

        for (int i = 0; i < schedules.size(); i++) {
            LoanRepaymentScheduleModel schedule = schedules.get(i);
            schedule.setDeleted(true);

            RecalculationContext context = buildRecalculationContext(
                    schedule, product, interestComputeType, recalculationStartDate, i == 0,
                    i > 0 ? schedules.get(i - 1).getDueDate() : null);

            BigDecimal interestThis = amortizationBalance
                    .multiply(ratePerAnnum)
                    .multiply(context.dayFraction())
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            BigDecimal principalThis = emi.subtract(interestThis);
            if (principalThis.compareTo(BigDecimal.ZERO) < 0) {
                principalThis = BigDecimal.ZERO;
            }
            if (i == schedules.size() - 1 || principalThis.compareTo(amortizationBalance) > 0) {
                principalThis = amortizationBalance;
            }

            BigDecimal totalAmount = principalThis.add(interestThis)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
            BigDecimal outstandingBalance = amortizationBalance.subtract(principalThis)
                    .max(BigDecimal.ZERO)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            newSchedules.add(createRecalculatedSchedule(
                    schedule,
                    roundBigDecimalAmount(totalAmount),
                    roundBigDecimalAmount(principalThis),
                    roundBigDecimalAmount(interestThis),
                    roundBigDecimalAmount(amortizationBalance),
                    roundBigDecimalAmount(outstandingBalance),
                    context.scheduleStartDate(),
                    context.effectivePeriodDays()
            ));

            amortizationBalance = outstandingBalance;
        }

        loanRepaymentScheduleRepository.saveAll(schedules);
        loanRepaymentScheduleRepository.saveAll(newSchedules);
    }

    private void updateSchedulesEqualPrincipal(List<LoanRepaymentScheduleModel> schedules,
                                               BigDecimal previousInterestRatePct,
                                               BigDecimal newInterestRatePct,
                                               LoanModel loan,
                                               ProductResponseDto product,
                                               LocalDate recalculationStartDate) {
        String interestComputeType = (String) CommonUtil.getComputeDays(product).get("computeType");
        BigDecimal ratePerAnnum = newInterestRatePct
                .divide(BigDecimal.valueOf(100), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        BigDecimal openingBalance = determineOpeningBalanceForRecalculation(schedules.get(0), loan);
        BigDecimal fixedPrincipalPayment = openingBalance
                .divide(BigDecimal.valueOf(schedules.size()), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        BigDecimal amortizationBalance = openingBalance;
        BigDecimal totalPrincipalPaid = BigDecimal.ZERO;
        List<LoanRepaymentScheduleModel> newSchedules = new ArrayList<>();

        log.info("Recalculating equal-principal schedules for loan {} using V1-style flow (oldRate={}%, newRate={}%)",
                loan.getLoanAccount(), previousInterestRatePct, newInterestRatePct);

        for (int i = 0; i < schedules.size(); i++) {
            LoanRepaymentScheduleModel schedule = schedules.get(i);
            schedule.setDeleted(true);

            RecalculationContext context = buildRecalculationContext(
                    schedule, product, interestComputeType, recalculationStartDate, i == 0,
                    i > 0 ? schedules.get(i - 1).getDueDate() : null);

            BigDecimal interestThis = amortizationBalance
                    .multiply(ratePerAnnum)
                    .multiply(context.dayFraction())
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            BigDecimal principalThis = fixedPrincipalPayment;
            if (i == schedules.size() - 1) {
                principalThis = openingBalance.subtract(totalPrincipalPaid);
            }

            BigDecimal totalAmount = principalThis.add(interestThis)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
            BigDecimal outstandingBalance = amortizationBalance.subtract(principalThis)
                    .max(BigDecimal.ZERO)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            newSchedules.add(createRecalculatedSchedule(
                    schedule,
                    roundBigDecimalAmount(totalAmount),
                    roundBigDecimalAmount(principalThis),
                    roundBigDecimalAmount(interestThis),
                    roundBigDecimalAmount(amortizationBalance),
                    roundBigDecimalAmount(outstandingBalance),
                    context.scheduleStartDate(),
                    context.effectivePeriodDays()
            ));

            amortizationBalance = outstandingBalance;
            totalPrincipalPaid = totalPrincipalPaid.add(principalThis);
        }

        loanRepaymentScheduleRepository.saveAll(schedules);
        loanRepaymentScheduleRepository.saveAll(newSchedules);
    }

    private void updateSchedulesFixed(List<LoanRepaymentScheduleModel> schedules,
                                      BigDecimal previousInterestRatePct,
                                      BigDecimal newInterestRatePct,
                                      LoanModel loan,
                                      ProductResponseDto product,
                                      LocalDate recalculationStartDate) {
        String interestComputeType = (String) CommonUtil.getComputeDays(product).get("computeType");
        BigDecimal ratePerAnnum = newInterestRatePct
                .divide(BigDecimal.valueOf(100), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        BigDecimal openingBalance = determineOpeningBalanceForRecalculation(schedules.get(0), loan);
        BigDecimal fixedPrincipalPayment = openingBalance
                .divide(BigDecimal.valueOf(schedules.size()), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        BigDecimal amortizationBalance = openingBalance;
        BigDecimal totalPrincipalPaid = BigDecimal.ZERO;
        List<LoanRepaymentScheduleModel> newSchedules = new ArrayList<>();

        log.info("Recalculating fixed schedules for loan {} using V1-style flow (oldRate={}%, newRate={}%)",
                loan.getLoanAccount(), previousInterestRatePct, newInterestRatePct);

        for (int i = 0; i < schedules.size(); i++) {
            LoanRepaymentScheduleModel schedule = schedules.get(i);
            schedule.setDeleted(true);

            RecalculationContext context = buildRecalculationContext(
                    schedule, product, interestComputeType, recalculationStartDate, i == 0,
                    i > 0 ? schedules.get(i - 1).getDueDate() : null);

            BigDecimal interestThis = openingBalance
                    .multiply(ratePerAnnum)
                    .multiply(context.dayFraction())
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            BigDecimal principalThis = fixedPrincipalPayment;
            if (i == schedules.size() - 1) {
                principalThis = openingBalance.subtract(totalPrincipalPaid);
            }

            BigDecimal totalAmount = principalThis.add(interestThis)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
            BigDecimal outstandingBalance = amortizationBalance.subtract(principalThis)
                    .max(BigDecimal.ZERO)
                    .setScale(CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);

            newSchedules.add(createRecalculatedSchedule(
                    schedule,
                    roundBigDecimalAmount(totalAmount),
                    roundBigDecimalAmount(principalThis),
                    roundBigDecimalAmount(interestThis),
                    roundBigDecimalAmount(amortizationBalance),
                    roundBigDecimalAmount(outstandingBalance),
                    context.scheduleStartDate(),
                    context.effectivePeriodDays()
            ));

            amortizationBalance = outstandingBalance;
            totalPrincipalPaid = totalPrincipalPaid.add(principalThis);
        }

        loanRepaymentScheduleRepository.saveAll(schedules);
        loanRepaymentScheduleRepository.saveAll(newSchedules);
    }

    private void updateSchedulesBullet(List<LoanRepaymentScheduleModel> schedules,
                                       BigDecimal previousInterestRatePct,
                                       BigDecimal newInterestRatePct,
                                       LoanModel loan,
                                       ProductResponseDto product,
                                       LocalDate recalculationStartDate) {
        Map<String, Object> computeDays = CommonUtil.getComputeDays(product);
        int daysInYear = (int) computeDays.get("year");
        String interestComputeType = (String) computeDays.get("computeType");
        BigDecimal ratePerAnnum = newInterestRatePct
                .divide(BigDecimal.valueOf(100), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
        BigDecimal openingBalance = determineOpeningBalanceForRecalculation(schedules.get(0), loan);

        List<LoanRepaymentScheduleModel> newSchedules = new ArrayList<>();
        List<RecalculationContext> contexts = new ArrayList<>();
        long totalEffectiveDays = 0;
        for (int i = 0; i < schedules.size(); i++) {
            RecalculationContext context = buildRecalculationContext(
                    schedules.get(i), product, interestComputeType, recalculationStartDate, i == 0,
                    i > 0 ? schedules.get(i - 1).getDueDate() : null);
            contexts.add(context);
            totalEffectiveDays += context.effectivePeriodDays();
        }

        BigDecimal totalInterest = openingBalance
                .multiply(ratePerAnnum)
                .multiply(BigDecimal.valueOf(totalEffectiveDays))
                .divide(BigDecimal.valueOf(daysInYear), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

        BulletType bulletType = loan.getBulletType() == null ? BulletType.INTEREST_REPAYMENT : loan.getBulletType();
        BigDecimal principalPerPeriod = schedules.isEmpty()
                ? BigDecimal.ZERO
                : openingBalance.divide(BigDecimal.valueOf(schedules.size()), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
        BigDecimal outstandingPrincipal = openingBalance;

        log.info("Recalculating bullet schedules for loan {} using V1-style flow (oldRate={}%, newRate={}%)",
                loan.getLoanAccount(), previousInterestRatePct, newInterestRatePct);

        for (int i = 0; i < schedules.size(); i++) {
            LoanRepaymentScheduleModel schedule = schedules.get(i);
            schedule.setDeleted(true);
            RecalculationContext context = contexts.get(i);
            BigDecimal principalThis;
            BigDecimal interestThis;
            BigDecimal totalAmount;
            BigDecimal openingPrincipal = outstandingPrincipal;
            BigDecimal outstandingBalance;

            switch (bulletType) {
                case PRINCIPAL_REPAYMENT -> {
                    principalThis = i == schedules.size() - 1 ? outstandingPrincipal : principalPerPeriod.min(outstandingPrincipal);
                    interestThis = i == schedules.size() - 1 ? totalInterest : BigDecimal.ZERO;
                    totalAmount = principalThis.add(interestThis);
                    outstandingBalance = outstandingPrincipal.subtract(principalThis).max(BigDecimal.ZERO);
                }
                case NO_REPAYMENT -> {
                    principalThis = i == schedules.size() - 1 ? outstandingPrincipal : BigDecimal.ZERO;
                    interestThis = i == schedules.size() - 1 ? totalInterest : BigDecimal.ZERO;
                    totalAmount = principalThis.add(interestThis);
                    outstandingBalance = i == schedules.size() - 1 ? BigDecimal.ZERO : outstandingPrincipal;
                }
                case INTEREST_REPAYMENT -> {
                    principalThis = i == schedules.size() - 1 ? outstandingPrincipal : BigDecimal.ZERO;
                    interestThis = totalInterest;
                    totalAmount = principalThis.add(interestThis);
                    outstandingBalance = i == schedules.size() - 1 ? BigDecimal.ZERO : outstandingPrincipal;
                }
                default -> throw new BadRequestException("Unsupported bullet type " + bulletType);
            }

            newSchedules.add(createRecalculatedSchedule(
                    schedule,
                    roundBigDecimalAmount(totalAmount),
                    roundBigDecimalAmount(principalThis),
                    roundBigDecimalAmount(interestThis),
                    roundBigDecimalAmount(openingPrincipal),
                    roundBigDecimalAmount(outstandingBalance),
                    context.scheduleStartDate(),
                    context.effectivePeriodDays()
            ));

            outstandingPrincipal = outstandingBalance;
        }

        loanRepaymentScheduleRepository.saveAll(schedules);
        loanRepaymentScheduleRepository.saveAll(newSchedules);
    }


    private int recalculatePeriodsInDay(LocalDate changeDate, LocalDate dueDate) {
        if (changeDate == null || dueDate == null) {
            return 0;
        }

        return Math.max(0, (int) ChronoUnit.DAYS.between(changeDate, dueDate));
    }

    private LocalDate deriveScheduleStartDate(LoanRepaymentScheduleModel schedule, LocalDate previousDueDate) {
        if (schedule.getScheduleStartDate() != null) {
            return schedule.getScheduleStartDate();
        }

        if (schedule.getPeriodsInDay() > 0) {
            return schedule.getDueDate().minusDays(schedule.getPeriodsInDay());
        }

        return previousDueDate != null ? previousDueDate : schedule.getDueDate();
    }

    private BigDecimal determineInterestBase(LoanRepaymentScheduleModel schedule, LoanModel loan) {
        BigDecimal openingBalance = defaultZero(schedule.getOpeningPrincipalBalance());
        if (openingBalance.compareTo(BigDecimal.ZERO) > 0) {
            return openingBalance;
        }

        BigDecimal outstandingBalance = defaultZero(schedule.getOutstandingPrincipalBalance());
        if (outstandingBalance.compareTo(BigDecimal.ZERO) > 0) {
            return outstandingBalance;
        }

        return defaultZero(loan.getPrincipal());
    }

    private BigDecimal determineOpeningBalanceForRecalculation(LoanRepaymentScheduleModel schedule, LoanModel loan) {
        BigDecimal openingBalance = defaultZero(schedule.getOpeningPrincipalBalance());
        if (openingBalance.compareTo(BigDecimal.ZERO) > 0) {
            return openingBalance;
        }
        return determineInterestBase(schedule, loan);
    }

    private RecalculationContext buildRecalculationContext(LoanRepaymentScheduleModel schedule,
                                                           ProductResponseDto product,
                                                           String interestComputeType,
                                                           LocalDate recalculationStartDate,
                                                           boolean recalculateFirstSchedulePeriod,
                                                           LocalDate previousDueDate) {
        LocalDate scheduleStartDate = deriveScheduleStartDate(schedule, previousDueDate);
        if (recalculateFirstSchedulePeriod) {
            scheduleStartDate = recalculationStartDate;
        }
        int effectivePeriodDays = Math.max(0, (int) ChronoUnit.DAYS.between(scheduleStartDate, schedule.getDueDate()));
        BigDecimal dayFraction = calculateDayFraction(
                interestComputeType,
                product,
                scheduleStartDate,
                schedule.getDueDate(),
                effectivePeriodDays
        );
        return new RecalculationContext(scheduleStartDate, effectivePeriodDays, dayFraction);
    }

    private BigDecimal calculateDayFraction(String interestComputeType,
                                            ProductResponseDto product,
                                            LocalDate scheduleStartDate,
                                            LocalDate scheduleEndDate,
                                            int effectivePeriodDays) {
        if (DayCountConvention.ACTUAL_ACTUAL.name().equals(interestComputeType)) {
            return actualActualFraction(scheduleStartDate, scheduleEndDate);
        }

        return BigDecimal.valueOf(effectivePeriodDays)
                .divide(getDayCountFraction(interestComputeType, product, scheduleStartDate, scheduleEndDate), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_UP);
    }

    private BigDecimal getDayCountFraction(String interestComputeType,
                                           ProductResponseDto product,
                                           LocalDate scheduleStartDate,
                                           LocalDate scheduleEndDate) {
        return switch (DayCountConvention.valueOf(interestComputeType)) {
            case ACTUAL_30E -> BigDecimal.valueOf(360);
            case ACTUAL_365 -> BigDecimal.valueOf(365);
            case ACTUAL_360 -> BigDecimal.valueOf(360);
            case ACTUAL_ACTUAL -> BigDecimal.valueOf(resolveActualActualYearDays(scheduleStartDate, scheduleEndDate));
        };
    }

    private int resolveActualActualYearDays(LocalDate scheduleStartDate, LocalDate scheduleEndDate) {
        long daysBetween = ChronoUnit.DAYS.between(scheduleStartDate, scheduleEndDate);
        LocalDate midPoint = scheduleStartDate.plusDays(Math.max(0, daysBetween / 2));
        return midPoint.isLeapYear() ? 366 : 365;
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

    private int defaultCustomInterval(LoanModel loan) {
        return loan.getCustomTenor() == null || loan.getCustomTenor() <= 0 ? 1 : loan.getCustomTenor();
    }

    private int calculateFrequencyPerYear(LoanRepaymentFrequency frequency,
                                          LoanCustomTenorPeriod customUnit,
                                          int customInterval,
                                          int daysInYear) {
        return switch (frequency) {
            case DAILY -> daysInYear;
            case WEEKLY -> 52;
            case MONTHLY -> 12;
            case QUARTERLY -> 4;
            case BI_ANNUALLY -> 2;
            case ANNUALLY -> 1;
            case CUSTOM -> switch (customUnit) {
                case DAYS -> Math.max(1, daysInYear / customInterval);
                case WEEKS -> Math.max(1, 52 / customInterval);
                case MONTHS -> Math.max(1, 12 / customInterval);
                case QUARTERS -> Math.max(1, 4 / customInterval);
                case YEARS -> Math.max(1, 1 / customInterval);
                default -> throw new IllegalArgumentException("Unsupported custom unit: " + customUnit);
            };
        };
    }

    private LoanRepaymentScheduleModel createRecalculatedSchedule(LoanRepaymentScheduleModel schedule,
                                                                  BigDecimal totalAmount,
                                                                  BigDecimal principal,
                                                                  BigDecimal interest,
                                                                  BigDecimal openingPrincipalBalance,
                                                                  BigDecimal outstandingPrincipalBalance,
                                                                  LocalDate scheduleStartDate,
                                                                  int periodsInDay) {
        LoanRepaymentScheduleModel newSchedule = createNewSchedule(schedule, totalAmount, interest);
        BigDecimal principalPaid = defaultZero(schedule.getPrincipalPaid());
        BigDecimal interestPaid = defaultZero(schedule.getInterestPaid());
        BigDecimal outstandingInterestBalance = interest.subtract(interestPaid).max(BigDecimal.ZERO);

        newSchedule.setPrincipal(principal);
        newSchedule.setOpeningPrincipalBalance(openingPrincipalBalance);
        newSchedule.setOutstandingPrincipalBalance(outstandingPrincipalBalance);
        newSchedule.setScheduleStartDate(scheduleStartDate);
        newSchedule.setPeriodsInDay(periodsInDay);
        newSchedule.setInterest(interest);
        newSchedule.setInterestPaid(interestPaid);
        newSchedule.setPrincipalPaid(principalPaid);
        newSchedule.setOutstandingInterestBalance(outstandingInterestBalance);
        newSchedule.setTotalOutstandingBalance(
                outstandingPrincipalBalance
                        .add(defaultZero(schedule.getOutstandingPenaltyBalance()))
                        .add(outstandingInterestBalance)
        );
        return newSchedule;
    }

    private record RecalculationContext(LocalDate scheduleStartDate,
                                        int effectivePeriodDays,
                                        BigDecimal dayFraction) {
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }


    private void updateSchedules(List<LoanRepaymentScheduleModel> schedules, BigDecimal interestRate, LoanModel loan) {
        List<LoanRepaymentScheduleModel> newSchedules = new ArrayList<>();

        if(loan.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE) ||
                loan.getRepaymentPattern().equals(LoanRepaymentPattern.EQUAL_PRINCIPAL)){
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
        newSchedule.setFees(schedule.getFees());
        newSchedule.setPenalty(schedule.getPenalty());
        newSchedule.setPenaltyOnInterest(schedule.getPenaltyOnInterest());
        newSchedule.setPenaltyOnPrincipal(schedule.getPenaltyOnPrincipal());
        newSchedule.setInterestAccrued(schedule.getInterestAccrued());
        newSchedule.setFeesAccrued(schedule.getFeesAccrued());
        newSchedule.setFeesPaid(schedule.getFeesPaid());
        newSchedule.setTaxes(schedule.getTaxes());
        newSchedule.setTaxesPaid(schedule.getTaxesPaid());
        newSchedule.setPenaltyPaid(schedule.getPenaltyPaid());

        BigDecimal interestPaid = defaultZero(schedule.getInterestPaid());
        BigDecimal interestAccrued = schedule.getInterestAccrued();
        BigDecimal outstandingInterestBase = (interestAccrued != null && interestAccrued.compareTo(BigDecimal.ZERO) > 0)
                ? interestAccrued
                : interest;
        BigDecimal outstandingInterestBalance = outstandingInterestBase.subtract(interestPaid).max(BigDecimal.ZERO);

        newSchedule.setTotalAmountPaid(defaultZero(schedule.getTotalAmountPaid()));
        newSchedule.setPrincipalPaid(defaultZero(schedule.getPrincipalPaid()));
        newSchedule.setInterestPaid(interestPaid);
        newSchedule.setOutstandingPenaltyBalance(schedule.getOutstandingPenaltyBalance());
        newSchedule.setOutstandingPrincipalBalance(schedule.getOutstandingPrincipalBalance());
        newSchedule.setOutstandingInterestBalance(outstandingInterestBalance);
        newSchedule.setTotalOutstandingBalance(
                defaultZero(schedule.getOutstandingPrincipalBalance())
                        .add(defaultZero(schedule.getOutstandingPenaltyBalance()))
                        .add(outstandingInterestBalance)
        );
        newSchedule.setScheduleStartDate(schedule.getScheduleStartDate());
        newSchedule.setDeferredInterest(schedule.getDeferredInterest());
        newSchedule.setPeriodsInDay(schedule.getPeriodsInDay());

        newSchedule.setOpeningPrincipalBalance(schedule.getOpeningPrincipalBalance());
        newSchedule.setPaymentStatus(schedule.getPaymentStatus());
        newSchedule.setLoanStatus(schedule.getLoanStatus());
        newSchedule.setDateFullyPaid(schedule.getDateFullyPaid());
        newSchedule.setCreatedBy(schedule.getCreatedBy());
        newSchedule.setCreatedById(schedule.getCreatedById());
        newSchedule.setDateCreated(schedule.getDateCreated());
        newSchedule.setLastModifiedBy(schedule.getLastModifiedBy());
        newSchedule.setLastModifiedById(schedule.getLastModifiedById());
        newSchedule.setLastModifiedDate(LocalDateTime.now());
        newSchedule.setLoanId(schedule.getLoanId());
        newSchedule.setLienId(schedule.getLienId());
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
    public void processBulkInterestRate(List<LoanInterestRateDto> loanInterestRateDtos){

        EocDateChangeResponse.Value businessData = camsService.eocDate();
        if (businessData == null || businessData.getDate() == null) {
            throw new BadRequestException("Error retrieving business date");
        }
        LocalDate businessDate = LocalDate.parse(businessData.getDate());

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
                continue;
            }

            // Validate interest rate limit and only proceed if valid
            if (!validateMaxProductInterestLimitForBulkLoan(loan, loanInterestRateDto.getInterestRate())) {
                log.warn("Skipping loan account {} due to interest rate validation failure.", loan.getLoanAccount());
                continue;
            }
            processAndLogInterestRateUpdate(loan, loanInterestRateDto, businessDate);
        }
        log.info("Bulk interest rate update completed for {} loan accounts", loanInterestRateDtos.size());

    }

    private void processAndLogInterestRateUpdate(LoanModel loan, LoanInterestRateDto loanInterestRateDto, LocalDate businessDate) {
        log.info("Processing interest rate update for loan account: {}", loanInterestRateDto.getLoanAccount());

        BigDecimal oldInterestRate = loan.getInterestRate();
        updateLoanInterestRate(loan, loanInterestRateDto.getInterestRate());
        log.info("Loan found for account: {}, Current Interest Rate: {}%, old interest rate {}%", loan.getLoanAccount(), loan.getInterestRate(), oldInterestRate);
        processRepaymentSchedule(loan, oldInterestRate, loanInterestRateDto.getInterestRate(), businessDate);
//        logInterestRateHistory(loan, oldInterestRate);
        log.info("Logged interest rate change for loan account: {}", loan.getLoanAccount());
    }

    private void updateLoanInterestRate(LoanModel loan, BigDecimal newInterestRate) {
        loan.setInterestRate(newInterestRate);
        loanRepository.save(loan);
        log.info("Updated interest rate for loan account: {} to {}%", loan.getLoanAccount(), newInterestRate);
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

    private Optional<ProductModel> getProductForLoan(LoanModel loan) {
        return productRepository.findByIdAndIsActive(loan.getProductId());
    }



    private List<LoanModel> fetchLoansByAccountNumbers(List<String> loanAccounts) {
        return loanRepository.findByLoanAccountInAndStatus(loanAccounts, LoanStatus.DISBURSED);
    }




}

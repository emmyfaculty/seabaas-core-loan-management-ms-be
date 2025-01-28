package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.*;
import com.bazaratech.seabaas.dto.request.InterestRateHistoryRequestDto;
import com.bazaratech.seabaas.dto.request.RepaymentScheduleRequestDto;
import com.bazaratech.seabaas.dto.response.LoanRepaymentScheduleResponseDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.ExcelProcessingException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.lms.*;
import com.bazaratech.seabaas.repository.lms.*;
import com.bazaratech.seabaas.util.*;
import org.springframework.data.domain.Page;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;

import jakarta.servlet.http.HttpServletRequest;

import jakarta.transaction.Transactional;
import org.modelmapper.ModelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.swing.text.html.Option;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.bazaratech.seabaas.util.CommonUtil.*;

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
//    private final static Logger log = LoggerFactory.getLogger(LoanRepaymentScheduleService.class);
    @Autowired
    private LoggerUtil log;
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

    @Autowired
    public LoanRepaymentScheduleService(LoanRepository loanRepository,
            RetrieveProductCreditFactoryDetails productDetails,
            LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService, LoanRequestRepository loanRequestRepository,
            LoanTranchRepository loanTranchRepository,
            LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, ModelMapper modelMapper,
            CommonUtil commonUtil, InterestRateHistoryRepository interestRateHistoryRepository) {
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
                        new BigDecimal(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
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
                                    CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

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
                                    CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

                } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest))  {
                    periodicRepaymentAmount = outstandingPrincipal
                            .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()
                                    * Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                            repaymentDateDto.getRemainTenure())))
                            .divide(BigDecimal
                                    .valueOf(
                                            Math.pow((1 + effectiveInterestRatePerPeriod.getPeriodRate().doubleValue()),
                                                    repaymentDateDto.getRemainTenure()) - 1),
                                    CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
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
                } else {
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

                        if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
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
                        if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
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
                        if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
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
                totalInterestOnLoan = loanPrincipal.multiply(
                        effectiveInterestRatePerPeriod.getDailyRate().multiply(
                                BigDecimal.valueOf(effectiveInterestRatePerPeriod.getTotalTenorInDays())));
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
                        CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
                installmentInterest = totalInterestOnLoan.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

            } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Interest_only)) {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

                installmentInterest = totalInterestOnLoan.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()),
                        CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);

            } else if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_and_interest)) {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
                installmentInterest = totalInterestOnLoan.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure() - repaymentDateDto.getMoratoriumTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
            } else {
                installmentPrincipal = loanPrincipal.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
                installmentInterest = totalInterestOnLoan.divide(
                        BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION,
                        RoundingMode.HALF_EVEN);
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
                } else {
                    dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);
                    if (i > 0) {
                        scheduleStartDate = getRepayemntDueDate(loanDetails, i, dueDate);
                    }
                }

                if (loanDetails.getIsMoratoriumReq() && repaymentDateDto.getMoratoriumType().equals(MoratoriumTypeEnum.Principal_only)) {

                    if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {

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

                    if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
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


                    if (i < (repaymentDateDto.getMoratoriumTenure()-1)) {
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
                    nextLoanSchedule.setInterest(installmentInterest);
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

                    startDate = LocalDate.now().plusDays(moratoriumTenor);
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

                    startDate = LocalDate.now().plusWeeks(moratoriumTenor);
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

                    startDate = LocalDate.now().plusMonths(moratoriumTenor);
                    log.info("starDate months: {}", startDate);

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
            loanRepaymentScheduleDto.setTotalOutstandingBalance(
                    handleNullPointer(loanRepaymentScheduleModel != null && loanRepaymentScheduleModel.getOutstandingPrincipalBalance() != null ?
                            loanRepaymentScheduleModel.getOutstandingPrincipalBalance() : null).add(outStandingFeesBalance)
                            .add(outStandingInterestBalance).add(outStandingPenaltyBalance));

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

    @Transactional
    public List<LoanInterestRateDto> updateLoanInterestRates(MultipartFile file) throws IOException {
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
        List<LoanModel> loans = loanRepository.findByLoanAccountIn(loanAccounts);

        //map loans by account number for easy access and avoid inner looping
        Map<String, LoanModel> loanMap = loans.stream()
                .collect(Collectors.toMap(LoanModel::getLoanAccount, loan -> loan));

        updateLoanInterest(loanInterestRateDtos, loanMap);

    }
    @Transactional
    @Async
    private void updateLoanInterest(List<LoanInterestRateDto> loanInterestRateDtos, Map<String, LoanModel> loanMap){
        for(LoanInterestRateDto newLoanInterestRateDto : loanInterestRateDtos) {
            LoanModel loan = loanMap.get(newLoanInterestRateDto.getLoanAccount());

            if(loan == null){
                log.warn("Loan account not found: {}", newLoanInterestRateDto.getLoanAccount());
                continue;
            }
            try {
                //update the interest rate and save the loan
                BigDecimal oldInterestRate = loan.getInterestRate();
                loan.setInterestRate(newLoanInterestRateDto.getInterestRate());

                //TODO:check if the new interest rate is not higher than the product of the loan
                //save new interest for eoc processing
                LoanModel newLoanModelInterestRate = loanRepository.save(loan);

                //get all repayment schedules for the loan by due date
                List<LoanRepaymentScheduleModel> allSchedules = loanRepaymentScheduleRepository.findByLoanIdOrderByDueDateAsc(loan.getLoanId());

                //find the first schedule where the recalculation starts
                LocalDate recalculationStartDate = LocalDate.now();
                List<LoanRepaymentScheduleModel> schedulesToUpdate = allSchedules.stream()
                        .filter(schedule -> schedule.getDueDate().isAfter(recalculationStartDate)
                                || schedule.getDueDate().equals(recalculationStartDate))
                        .toList();

                if (schedulesToUpdate.isEmpty()) {
                    log.info("No schedule to updated for loan account {}", newLoanInterestRateDto.getLoanAccount());
                }

                //group schedules by loaniD
                Map<UUID, List<LoanRepaymentScheduleModel>> scheduleByLoanId = schedulesToUpdate.stream()
                        .collect(Collectors.groupingBy(LoanRepaymentScheduleModel::getLoanId));

                List<UUID> loanIds = new ArrayList<>(scheduleByLoanId.keySet());
                List<LoanModel> loans = loanRepository.findAllById(loanIds);

                if(loans.isEmpty()){
                    log.error("No loans found for the provided schedules");
                    return;
                }
                //map loans by loan id
                Map<UUID, LoanModel> mappedLoans = loans.stream()
                        .collect(Collectors.toMap(LoanModel::getLoanId, mappedLoan ->mappedLoan
                                ));

                for (Map.Entry<UUID, List<LoanRepaymentScheduleModel>> entry : scheduleByLoanId.entrySet()) {
                    UUID loanId = entry.getKey();
                    List<LoanRepaymentScheduleModel> schedulesForLoan = entry.getValue();
                    LoanModel loanToGenerateSchedule = mappedLoans.get(loanId);

                    // Sum the principal for the schedules
                    BigDecimal totalPrincipal = schedulesForLoan.stream()
                            .map(LoanRepaymentScheduleModel::getPrincipal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    //generate the new repayment schedule going forward
                   LoanRepaymentScheduleDto[] newRepaymentSchedules = generateLoanRepaymentSchedule(loanToGenerateSchedule, false, true,
                            false, false, totalPrincipal);
                   log.info("Updated repayment schedule: {}", (Object) newRepaymentSchedules);

                    // Update the schedules with the new repayment data
                    for (int i = 0; i < schedulesForLoan.size() && i < newRepaymentSchedules.length; i++) {
                        LoanRepaymentScheduleModel scheduleToUpdate = schedulesForLoan.get(i);
                        LoanRepaymentScheduleDto newSchedule = newRepaymentSchedules[i];

                        scheduleToUpdate.setDueDate(newSchedule.getDueDate());
                        scheduleToUpdate.setTotalAmount(newSchedule.getTotalAmount());
                        scheduleToUpdate.setPrincipal(newSchedule.getPrincipal());
                        scheduleToUpdate.setInterest(newSchedule.getInterest());
                        scheduleToUpdate.setOutstandingPrincipalBalance(newSchedule.getOutstandingPrincialBalance());
                        scheduleToUpdate.setInterestAccrued(newSchedule.getAccuredInterest());
                        scheduleToUpdate.setPaymentStatus(newSchedule.getPaymentStatus());
                    }
                    loanRepaymentScheduleRepository.saveAll(schedulesForLoan);
                }

                // Log the operation
                log.info("Updated interest rate for loan {} from {}% to {}%, recalculated {} schedules",
                        loan.getLoanAccount(), oldInterestRate, newLoanInterestRateDto.getInterestRate(), schedulesToUpdate.size());
            } catch (Exception e) {
                assert loan != null;
                log.error("Failed to update interest rate for loan account {}: {}",
                        loan.getLoanAccount(), e.getMessage());
                throw new ExcelProcessingException("Failed to update interest rate for loan account: " +
                        loan.getLoanAccount(), e);
            }

        }
    }


    @Transactional
    public void updateSingleLoanInterestRate(LoanInterestRateDto loanInterestRateDto) {
        log.info("Starting interest rate update for loan account: {}", loanInterestRateDto.getLoanAccount());

        try {
            // Fetch the loan by account
            LoanModel loan = loanRepository.findByLoanAccountAndStatus(loanInterestRateDto.getLoanAccount(), LoanStatus.DISBURSED )
                    .orElseThrow(()-> new NotFoundException("Loan account not found or not in DISBURSED status: " + loanInterestRateDto.getLoanAccount()));

            log.info("Loan found for account: {}, Current Interest Rate: {}%", loan.getLoanAccount(), loan.getInterestRate());

            // Update the interest rate
            BigDecimal oldInterestRate = loan.getInterestRate();
            loan.setInterestRate(loanInterestRateDto.getInterestRate());
            LoanModel updatedLoan = loanRepository.save(loan);

            log.info("Updated interest rate for loan account: {} from {}% to {}%",
                    loan.getLoanAccount(), oldInterestRate, loanInterestRateDto.getInterestRate());

            // Fetch all repayment schedules for the loan
            List<LoanRepaymentScheduleModel> allSchedules = loanRepaymentScheduleRepository
                    .findAllUnpaidScheduleByLoanIdAndIsDeleted(updatedLoan.getLoanId())
                    .orElseThrow(()-> new NotFoundException("No unpaid repayment schedules found for loan account: " + loan.getLoanAccount()));

            if (allSchedules.isEmpty()) {
                log.warn("No repayment schedules found for loan account: {}", loan.getLoanAccount());
                return;
            }
            log.info("Found {} repayment schedules for loan account: {}", allSchedules.size(), loan.getLoanAccount());

            // Filter schedules for recalculation
            LocalDate recalculationStartDate = LocalDate.now();
            List<LoanRepaymentScheduleModel> schedulesToUpdate = allSchedules.stream()
                    .filter(schedule -> !schedule.getDueDate().isBefore(recalculationStartDate)) // Includes today or future dates
                    .toList();

            if (schedulesToUpdate.isEmpty()) {
                log.info("No schedules to update for loan account: {} as of date: {}",
                        loan.getLoanAccount(), recalculationStartDate);
                return;
            }

            log.info("{} schedules selected for recalculation for loan account: {}",
                    schedulesToUpdate.size(), loan.getLoanAccount());

            // Calculate total principal
            BigDecimal totalPrincipal = schedulesToUpdate.stream()
                    .map(LoanRepaymentScheduleModel::getPrincipal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            log.info("Total principal for schedules to update: {} for loan account: {}",
                    totalPrincipal, loan.getLoanAccount());

          schedulesToUpdate.forEach(schedule ->{
              BigDecimal newInterest = schedule.getPrincipal().multiply(loan.getInterestRate()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
              BigDecimal newTotalAmount = schedule.getPrincipal().add(newInterest);
              log.info("Updating schedule ID: {}, Principal: {}, New Interest: {}, New Total Amount: {}",
                      schedule.getId(), schedule.getPrincipal(), newInterest, newTotalAmount);

              // Update the schedule directly
              schedule.setInterest(newInterest);
              schedule.setTotalAmount(newTotalAmount);
          });
          UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
          InterestRateHistoryModel interestRateHistoryModel = new InterestRateHistoryModel();
         interestRateHistoryModel.setOldRate(oldInterestRate);
         interestRateHistoryModel.setNewRate(updatedLoan.getInterestRate());
         interestRateHistoryModel.setInitiatedBy(userProfile.getFirstname());

         interestRateHistoryRepository.save(interestRateHistoryModel);
         loanRepaymentScheduleRepository.saveAll(schedulesToUpdate);

          log.info("Successfully updated and saved {} repayment schedules for loan account: {}",
                    schedulesToUpdate.size(), loan.getLoanAccount());

        } catch (NotFoundException e) {
            log.error("Error during interest rate update: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error during interest rate update for loan account {}: {}",
                    loanInterestRateDto.getLoanAccount(), e.getMessage());
            throw new RuntimeException("Failed to update interest rate for loan account: " +
                    loanInterestRateDto.getLoanAccount(), e);
        }
    }

    public void updateSingleInterestRate(LoanInterestRateDto loanInterestRateDto){
        log.info("Starting interest rate update for loan account: {}", loanInterestRateDto.getLoanAccount());
        LoanModel loan = fetchLoan(loanInterestRateDto.getLoanAccount());

        BigDecimal oldInterestRate = loan.getInterestRate();
        updateLoanInterestRate(loan,  loanInterestRateDto.getInterestRate());
        log.info("Loan found for account: {}, Current Interest Rate: {}%", loan.getLoanAccount(), loan.getInterestRate());
        processRepaymentSchedule(loan);
//        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
//        InterestRateHistoryModel history = new InterestRateHistoryModel();
//        history.setOldRate(oldInterestRate);
//        history.setNewRate(newLoanModel.getInterestRate());
//        history.setInitiatedBy(userProfile.getFirstname());
//        interestRateHistoryRepository.save(history);
        logInterestRateHistory(loan, oldInterestRate);
        log.info("Logged interest rate change for loan account: {}", loan.getLoanAccount());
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

            updateSchedules(schedulesToUpdate, loan.getInterestRate());
            loanRepaymentScheduleRepository.saveAll(schedulesToUpdate);

            log.info("Updated and saved {} schedules in batch for loan account: {}", schedulesToUpdate.size(), loan.getLoanAccount());
            page++;
        } while (!schedulesPage.isLast());
    }

    private void updateSchedules(List<LoanRepaymentScheduleModel> schedules, BigDecimal interestRate) {
        schedules.forEach(schedule -> {
            BigDecimal newInterest = schedule.getPrincipal().multiply(interestRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            BigDecimal newTotalAmount = schedule.getPrincipal().add(newInterest);

            log.info("Updating schedule ID: {}, Principal: {}, New Interest: {}, New Total Amount: {}",
                    schedule.getId(), schedule.getPrincipal(), newInterest, newTotalAmount);
            schedule.setInterest(newInterest);
            schedule.setTotalAmount(newTotalAmount);
        });
    }

    private void logInterestRateHistory(LoanModel loan, BigDecimal oldInterestRate) {
        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        InterestRateHistoryModel history = new InterestRateHistoryModel();
        history.setOldRate(oldInterestRate);
        history.setNewRate(loan.getInterestRate());
        history.setInitiatedBy(userProfile.getFirstname());
        interestRateHistoryRepository.save(history);
        log.info("Logged interest rate change for loan account: {}", loan.getLoanAccount());
    }




}

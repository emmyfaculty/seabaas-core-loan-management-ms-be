package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.RepaymentDateDto;
import com.bazaratech.seabaas.dto.request.RepaymentScheduleRequestDto;
import com.bazaratech.seabaas.dto.response.LoanRepaymentScheduleResponseDto;
import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.LoanRequestModel;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.LoanRequestRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import com.bazaratech.seabaas.util.SystemsAuditUtil;

import static com.bazaratech.seabaas.util.CommonUtil.convertCustomTenorToDays;
import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class LoanRepaymentScheduleService {
    private final static Logger log = LoggerFactory.getLogger(LoanRepaymentScheduleService.class);
    private final LoanRepository loanRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    private final RetrieveProductCreditFactoryDetails productDetails;
    DecimalFormat decimalFormat = new DecimalFormat("##.00");
    Map<String, String> changedFields = new HashMap<>();

    @Autowired
    public LoanRepaymentScheduleService(LoanRepository loanRepository,
            RetrieveProductCreditFactoryDetails productDetails,
            LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil,
            AuditLogPublisherService auditLogPublisherService, LoanRequestRepository loanRequestRepository) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.loanRequestRepository = loanRequestRepository;
        this.productDetails = productDetails;
    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(UUID loanId,
                                                                    Boolean isLoanRequest,
            Boolean isPartLiquidation) {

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

            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                    || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            return generateLoanRepaymentSchedule(loanDetails, isLoanRequest,
                    isPartLiquidation);

        } else if (!(reqOptional == null) && reqOptional.isPresent()) {
            LoanModel loanDetails = new LoanModel();
            LoanRequestModel loanRequest = reqOptional.get();

            BeanUtils.copyProperties(loanRequest, loanDetails);
            loanDetails.setLoanId(loanRequest.getRequestId());

            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                    || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            return generateLoanRepaymentSchedule(loanDetails, isLoanRequest,
                    isPartLiquidation);

        } else {
            UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
            String token = CommonUtil.getCurrentUserToken();
            HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,
                    "", "", LocalDateTime.now(), "generate-repayment-schedule", changedFields.toString(), null, "", "", httpServletRequest, token, userProfile);
            throw new BadRequestException("Loan with loan ID " + loanId + " not found");
        }

    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(RepaymentScheduleRequestDto request,
                                                                    Boolean isLoanRequest,
            Boolean isPartLiquidation) {

        // Create a LoanModel to generate repayment schedule on the fly
        // Copying all the other loan feilds from original loan

        LoanModel oldLoanRequest =  loanRepository.findById(request.getLoanId()).orElseThrow(() -> new NotFoundException("Loan not found"));
    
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
        oldLoanRequest.setRepaymentStartDate(request.getRepaymentStartDate());

        return generateLoanRepaymentSchedule(oldLoanRequest, isLoanRequest,
                isPartLiquidation);
    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(LoanModel loanDetails,
                                                                    Boolean isLoanRequest, Boolean isPartLiquidation) {

        UserProfileDto userProfile = CommonUtil.getCurrentUserProfile();
        String token = CommonUtil.getCurrentUserToken();
        HttpServletRequest httpServletRequest = CommonUtil.getCurrentHttpServletRequest();
                                                                
        LocalDate startDate = LocalDate.now();
        if (loanDetails.getRepaymentStartDate() != null) {
            startDate = loanDetails.getRepaymentStartDate();
        }

        if (loanDetails.getRepaymentFrequency().equals("CUSTOM")){
            startDate = loanDetails.getCustomStartDate().toLocalDateTime().toLocalDate();
         }

        if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
            throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
        }

        // calculate interest on the loan
        BigDecimal totalInterestOnLoan;
        BigDecimal periodicRepaymentAmount;
        BigDecimal loanPrincipal; // loan principal declared here

        EffectiveLoanDetailsDto effectiveInterestRatePerPeriod = getEffectiveLoanDetails(loanDetails);
        RepaymentDateDto repaymentDateDto = calculateFirstRepaymentDate(loanDetails,
                effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms(), startDate);
        LoanRepaymentScheduleDto[] finalLoanSchedule = new LoanRepaymentScheduleDto[repaymentDateDto
                .getRemainTenure()];

        // calculate loan principal by factoring in equity contribution
        // TODO: refactor this to a method to use the isEquityContribution flag once done from frontend 
        if (loanDetails.getEquityContribution() != null) {
            BigDecimal equityContribution = loanDetails.getPrincipal()
                .multiply(new BigDecimal(loanDetails.getEquityContribution()))
                .divide(new BigDecimal(100),  CommonUtil.LARGE_DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);

            loanPrincipal = loanDetails.getPrincipal().subtract(equityContribution);
        } else {
            loanPrincipal = loanDetails.getPrincipal();
        }

        if (loanPrincipal.doubleValue() <= 0) {
            throw new BadRequestException("Invalid loan principal: Principal cannot be less than or equal to 0.0");
            }

        if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {

            BigDecimal installmentInterest = BigDecimal.ZERO;
            BigDecimal installmentPrincipal;
            BigDecimal outstandingPrincipal = loanPrincipal;

            // if(effectiveInterestRatePerPeriod.getDailyRate()==0.0 ){
            //     periodicRepaymentAmount = outstandingPrincipal.divide(new BigDecimal(repaymentDateDto.getRemainTenure()),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            // } else {
            //     periodicRepaymentAmount = outstandingPrincipal
            //         .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getDailyRate().doubleValue() * Math.pow((1 + effectiveInterestRatePerPeriod.getDailyRate().doubleValue()), repaymentDateDto.getRemainTenure())))
            //         .divide(BigDecimal.valueOf(Math.pow((1 + effectiveInterestRatePerPeriod.getDailyRate().doubleValue()), repaymentDateDto.getRemainTenure()) - 1),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            // }

            if(BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getDailyRate())){
                periodicRepaymentAmount = outstandingPrincipal.divide(new BigDecimal(repaymentDateDto.getRemainTenure()),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            } else {
                periodicRepaymentAmount = outstandingPrincipal
                    .multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getDailyRate().doubleValue() * Math.pow((1 + effectiveInterestRatePerPeriod.getDailyRate().doubleValue()), repaymentDateDto.getRemainTenure())))
                    .divide(BigDecimal.valueOf(Math.pow((1 + effectiveInterestRatePerPeriod.getDailyRate().doubleValue()), repaymentDateDto.getRemainTenure()) - 1),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            }
            
            int graceperiodAddition = 0;

            try {
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanDetails.getProductId());
                graceperiodAddition = getGracePeriodInDays(productResponseDto); // get grace period in days
            } catch (Exception e) {
                throw new BadRequestException("Error retrieving product details");
            }

            LocalDate repaymentDate = repaymentDateDto.getStartDate();


            for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {

                log.info("outstandingPrincipal: {}", outstandingPrincipal);
                log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getDailyRate());

                LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();                
                LocalDateTime dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);

                // set opening principal balance before repayment.
                nextLoanSchedule
                        .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                if(BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getDailyRate())) {
                    installmentPrincipal = periodicRepaymentAmount;
                    outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                } else {
                    installmentInterest = outstandingPrincipal.multiply(effectiveInterestRatePerPeriod.getDailyRate());
                    installmentPrincipal = periodicRepaymentAmount.subtract(installmentInterest);
                    outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal);
                }

                // set balance principal after repayment.
                nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                log.info("periodicRepaymentAmount: {}", periodicRepaymentAmount);
                log.info("installmentInterest: {}", installmentInterest);

                nextLoanSchedule.setDueDate(dueDate);
                nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));

                nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(periodicRepaymentAmount));
                nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                nextLoanSchedule.setInterest(roundBigDecimalAmount(installmentInterest));

                nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                nextLoanSchedule.setCreatedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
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


            if(BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getDailyRate())){
                totalInterestOnLoan = BigDecimal.ZERO;
            } else {
                totalInterestOnLoan = loanPrincipal.multiply(
                    effectiveInterestRatePerPeriod.getDailyRate().multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms())));
            }

            log.info("outstandingPrincipal: {}", loanPrincipal);
            log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getDailyRate());
            log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms());
            log.info("totalInterestOnLoan: {}", totalInterestOnLoan);

            periodicRepaymentAmount = loanPrincipal.add(totalInterestOnLoan).divide(BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            BigDecimal outstandingPrincipal = loanPrincipal;
            BigDecimal installmentPrincipal = loanPrincipal.divide(BigDecimal.valueOf(repaymentDateDto.getRemainTenure()),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            BigDecimal installmentInterest = totalInterestOnLoan.divide(BigDecimal.valueOf(repaymentDateDto.getRemainTenure()),  CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
            
            int graceperiodAddition = 0;

            try {
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanDetails.getProductId());
                graceperiodAddition = getGracePeriodInDays(productResponseDto); // get grace period in days
            } catch (Exception e) {
                throw new BadRequestException("Error retrieving product details");
            }

            log.info("periodicRepaymentAmount: {}", periodicRepaymentAmount);

            for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {
                LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                LocalDate repaymentDate = repaymentDateDto.getStartDate();
                LocalDateTime dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);

                nextLoanSchedule.setDueDate(dueDate);
                nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));

                nextLoanSchedule.setTotalAmount(roundBigDecimalAmount(periodicRepaymentAmount));
                nextLoanSchedule.setPrincipal(roundBigDecimalAmount(installmentPrincipal));
                nextLoanSchedule.setInterest(roundBigDecimalAmount(installmentInterest));
                nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                nextLoanSchedule.setCreatedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                nextLoanSchedule.setCreatedById(userProfile.getId());
                nextLoanSchedule.setDateCreated(LocalDateTime.now());
                nextLoanSchedule.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                nextLoanSchedule.setLastModifiedById(userProfile.getId());
                nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                nextLoanSchedule.setLoanId(loanDetails.getLoanId());
                nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                nextLoanSchedule.setTenantId("tenant-id");

                // set opening principal balance before repayment.
                nextLoanSchedule
                        .setOpeningPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                outstandingPrincipal = outstandingPrincipal.subtract(installmentPrincipal).setScale(0, RoundingMode.HALF_UP);

                // set balance principal after repayment.
                nextLoanSchedule.setOutstandingPrincialBalance(roundBigDecimalAmount(outstandingPrincipal));

                finalLoanSchedule[i] = nextLoanSchedule;
            }

        } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {

            totalInterestOnLoan = loanPrincipal.multiply(effectiveInterestRatePerPeriod.getDailyRate().multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms())));

            
            if(BigDecimal.ZERO.equals(effectiveInterestRatePerPeriod.getDailyRate())){
                totalInterestOnLoan = BigDecimal.ZERO;
            } else {
                totalInterestOnLoan = loanPrincipal.multiply(effectiveInterestRatePerPeriod.getDailyRate().multiply(BigDecimal.valueOf(effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms())));
            }
            

            log.info("outstandingPrincipal: {}", loanPrincipal);
            log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getDailyRate());
            log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenorInRepaymentPeriodTerms());
            log.info("totalInterestOnLoan: {}", totalInterestOnLoan);

        // no principal is paid until the end of the loan tenor for bullet                                              // repayment
            BigDecimal outstandingPrincipal = loanPrincipal;
            int graceperiodAddition = 0;

            try {
                ProductResponseDto productResponseDto = productDetails.retrieveProductDetails(loanDetails.getProductId());
                graceperiodAddition = getGracePeriodInDays(productResponseDto); // get grace period in days
            } catch (Exception e) {
                throw new BadRequestException("Error retrieving product details");
            }


            for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {
                LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                LocalDate repaymentDate = repaymentDateDto.getStartDate();
                LocalDateTime dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);
                BigDecimal princpalPerSchedule = BigDecimal.ZERO;
                BigDecimal interestPerSchedule = BigDecimal.ZERO;


                if (loanDetails.getBulletType().equals(BulletType.PRINCIPAL_REPAYMENT)) {

                    periodicRepaymentAmount = outstandingPrincipal.divide(BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                    princpalPerSchedule = periodicRepaymentAmount;
                    interestPerSchedule = BigDecimal.ZERO;
                    outstandingPrincipal = outstandingPrincipal.subtract(periodicRepaymentAmount);

                    if (i == repaymentDateDto.getRemainTenure() - 1) {
                        princpalPerSchedule = periodicRepaymentAmount;
                        periodicRepaymentAmount = periodicRepaymentAmount.add(totalInterestOnLoan);
                        interestPerSchedule = totalInterestOnLoan;
                        outstandingPrincipal = BigDecimal.ZERO;           
                    }

                } else if (loanDetails.getBulletType().equals(BulletType.NO_REPAYMENT)) {
                    periodicRepaymentAmount = BigDecimal.ZERO;
                    princpalPerSchedule = BigDecimal.ZERO;
                    interestPerSchedule = BigDecimal.ZERO;

                    if (i == repaymentDateDto.getRemainTenure() - 1) {
                        princpalPerSchedule = outstandingPrincipal;
                        periodicRepaymentAmount = periodicRepaymentAmount.add(outstandingPrincipal).add(totalInterestOnLoan);
                        interestPerSchedule = totalInterestOnLoan;
                        outstandingPrincipal = BigDecimal.ZERO;           
                    }

                } else {

                    periodicRepaymentAmount = totalInterestOnLoan.divide(BigDecimal.valueOf(repaymentDateDto.getRemainTenure()), CommonUtil.DECIMAL_RESOLUTION, RoundingMode.HALF_EVEN);
                    princpalPerSchedule = BigDecimal.ZERO;
                    interestPerSchedule = periodicRepaymentAmount;
                    
                    if (i == repaymentDateDto.getRemainTenure() - 1) {
                        interestPerSchedule = periodicRepaymentAmount;
                        periodicRepaymentAmount = periodicRepaymentAmount.add(loanPrincipal);
                        princpalPerSchedule = outstandingPrincipal;
                        outstandingPrincipal = BigDecimal.ZERO;           
                    }

                } 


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
                nextLoanSchedule.setCreatedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                nextLoanSchedule.setCreatedById(userProfile.getId());
                nextLoanSchedule.setDateCreated(LocalDateTime.now());
                nextLoanSchedule.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                nextLoanSchedule.setLastModifiedById(userProfile.getId());
                nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                nextLoanSchedule.setLoanId(loanDetails.getLoanId());
                nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                nextLoanSchedule.setTenantId(userProfile.getTenant_id());

                finalLoanSchedule[i] = nextLoanSchedule;
            }
        } else {

            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService, loanDetails.getLoanId().toString(),""
                    ,LocalDateTime.now(),"generate-repayment-schedule",changedFields.toString(), CommonUtil.safeUUIDConverter(loanDetails.getLoanId()), "", "", httpServletRequest, token, userProfile);

            if(!isLoanRequest){
                updateLoanRepaymentSchedule(loanDetails.getLoanId(), finalLoanSchedule, loanDetails, repaymentDateDto.getStartDate(), isPartLiquidation);
            } 
            
            return finalLoanSchedule;
        }


        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, loanDetails.getLoanId().toString(),""
                ,LocalDateTime.now(),"generate-repayment-schedule",changedFields.toString(), CommonUtil.safeUUIDConverter(loanDetails.getLoanId()), loanDetails.getCustomerId(), loanDetails.getAcctNo(), httpServletRequest, token, userProfile);
        
           if(!isLoanRequest){
                updateLoanRepaymentSchedule(loanDetails.getLoanId(), finalLoanSchedule, loanDetails,repaymentDateDto.getStartDate(), isPartLiquidation);
            } 
        
        return finalLoanSchedule;
       
    }

    private RepaymentDateDto calculateFirstRepaymentDate(LoanModel loanDetails, int effectiveTenor, LocalDate startDate) {
        //LocalDate starDate = LocalDate.now();

        int remainTenure = effectiveTenor;
        int moratoriumTenor = loanDetails.getMoratoriumValue();

        log.info("called calculate First repayment date: {}" , loanDetails.getIsMoratoriumReq());
        log.info("loan Moratorium period:  {}" , loanDetails.getMoratoriumPeriod());

        if (loanDetails.getIsMoratoriumReq()) {

            if (loanDetails.getMoratoriumValue() > 0) {
                if (loanDetails.getMoratoriumPeriod().equals("DAYS")) {
                    if (loanDetails.getRepaymentFrequency().equals("DAILY")) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequency().equals("WEEKLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.DAYS_IN_WEEK;
                    } else if (loanDetails.getRepaymentFrequency().equals("MONTHLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                    } else if (loanDetails.getRepaymentFrequency().equals("QUARTERLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
                        switch(loanDetails.getCustomTenorDuration()) {
                            case WEEKS -> {
                                moratoriumTenor = moratoriumTenor / CommonUtil.DAYS_IN_WEEK;
                            }
                            case MONTHS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                            }
                            case QUARTERS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                            }
                            case YEARS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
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
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_HALF_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
                        switch(loanDetails.getCustomTenorDuration()) {
                            case WEEKS -> {
                                moratoriumTenor = moratoriumTenor;
                            }
                            case MONTHS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.WEEKS_IN_MONTH);
                            }
                            case QUARTERS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                            }
                            case YEARS -> {
                                moratoriumTenor = moratoriumTenor / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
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
                    } else if (loanDetails.getRepaymentFrequency().equals("MONTHLY"))  {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequency().equals("QUARTERLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_QUARTER;
                    } else if (loanDetails.getRepaymentFrequency().equals("BI_ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_HALF_YEAR;
                    } else if (loanDetails.getRepaymentFrequency().equals("ANNUALLY")) {
                        moratoriumTenor = moratoriumTenor / CommonUtil.MONTHS_IN_YEAR;
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")) {
                        switch(loanDetails.getCustomTenorDuration()) {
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
                        moratoriumTenor = moratoriumTenor * (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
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
                    } else if (loanDetails.getRepaymentFrequency().equals("CUSTOM")){
                        switch(loanDetails.getCustomTenorDuration()){
                            case WEEKS -> {
                                moratoriumTenor = moratoriumTenor * (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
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

            if (loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.INCLUDED_IN_LOAN)) {
                remainTenure = remainTenure - moratoriumTenor;
            } else {
                remainTenure = remainTenure;
            }

        }
    

        log.info("remainTenure: {}", remainTenure);
        log.info("final start date: {}", startDate);

        RepaymentDateDto repaymentDateDto = new RepaymentDateDto();
        repaymentDateDto.setStartDate(startDate);
        repaymentDateDto.setRemainTenure(remainTenure);
        return repaymentDateDto;

    }

    public static EffectiveLoanDetailsDto getEffectiveLoanDetails(LoanModel loanDetails) {
        BigDecimal dailyRate = BigDecimal.ZERO;
        int tenorInRepaymentFrequencyTerms = 0;
        BigDecimal denominator = BigDecimal.ZERO;

        switch(loanDetails.getRepaymentFrequency()) {
            case DAILY -> {
                tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.DAILY,
                        loanDetails.getTenorPeriod(), loanDetails.getTenorValue(), loanDetails);
                denominator = BigDecimal.valueOf(100L * CommonUtil.DAYS_IN_YEAR);
            }
            case WEEKLY -> {
                tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.WEEKLY,
                        loanDetails.getTenorPeriod(), loanDetails.getTenorValue(), loanDetails);
                denominator = BigDecimal.valueOf(100L * CommonUtil.WEEKS_IN_YEAR);
            }
            case MONTHLY -> {
                tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.MONTHLY,
                        loanDetails.getTenorPeriod(), loanDetails.getTenorValue(), loanDetails);
                denominator = BigDecimal.valueOf(100L * CommonUtil.MONTHS_IN_YEAR);
            }
            case QUARTERLY -> {
                tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.QUARTERLY,
                        loanDetails.getTenorPeriod(), loanDetails.getTenorValue(), loanDetails);
                denominator = BigDecimal.valueOf((100L * CommonUtil.MONTHS_IN_YEAR) / CommonUtil.MONTHS_IN_QUARTER);
            }
            case BI_ANNUALLY -> {
                tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.BI_ANNUALLY,
                        loanDetails.getTenorPeriod(), loanDetails.getTenorValue(), loanDetails);
                denominator = BigDecimal.valueOf((100L * CommonUtil.MONTHS_IN_YEAR) / CommonUtil.MONTHS_IN_HALF_YEAR);
            }
            case ANNUALLY -> {
                tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.ANNUALLY,
                        loanDetails.getTenorPeriod(), loanDetails.getTenorValue(), loanDetails);
                denominator = BigDecimal.valueOf(100);
            }
            case CUSTOM -> {
                switch (loanDetails.getCustomTenorDuration()) {
                    case WEEKS->{
                        tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.WEEKLY,LoanTenorPeriod.WEEKS,loanDetails.getCustomTenor(),loanDetails);
                        denominator = BigDecimal.valueOf(100L * CommonUtil.WEEKS_IN_YEAR);
                    }
                    case MONTHS->{
                        tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.MONTHLY,LoanTenorPeriod.MONTHS,loanDetails.getCustomTenor(),loanDetails);
                        denominator = BigDecimal.valueOf(100L * CommonUtil.MONTHS_IN_YEAR);
                    }
                    case QUARTERS->{
                        tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.QUARTERLY,LoanTenorPeriod.MONTHS,loanDetails.getCustomTenor(),loanDetails);
                        denominator = BigDecimal.valueOf((100 * CommonUtil.MONTHS_IN_YEAR) / CommonUtil.MONTHS_IN_QUARTER);
                    }
                    case YEARS->{
                        tenorInRepaymentFrequencyTerms = convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency.ANNUALLY,LoanTenorPeriod.YEARS,loanDetails.getCustomTenor(),loanDetails);
                        denominator = BigDecimal.valueOf(100);
                    }
                }
            }
        }

        BigDecimal interestRate = loanDetails.getInterestRate();

        log.info("interestRate: {}", interestRate);
        log.info("denominator: {}", denominator);

        if (interestRate != null && interestRate.compareTo(BigDecimal.ZERO) != 0) {
            dailyRate = interestRate.divide(denominator, 6, RoundingMode.HALF_UP);
        }

        log.info("daily rate: {}", dailyRate);

        EffectiveLoanDetailsDto effectiveLoanDetails = new EffectiveLoanDetailsDto();
        effectiveLoanDetails.setDailyRate(dailyRate);
        effectiveLoanDetails.setTenorInRepaymentPeriodTerms(tenorInRepaymentFrequencyTerms);
        return effectiveLoanDetails;
    }

    public static int getGracePeriodInDays(ProductResponseDto productResponseDto) {
        int gracePeriod = 0;

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null &&
                productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure() != null) {
            gracePeriod = switch (productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodTenure()) {
                case HOURS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue();
                case DAYS ->  productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue();
                case WEEKS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue() * CommonUtil.DAYS_IN_WEEK;
                case MONTHS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue() * CommonUtil.DAYS_IN_MONTH;
                case YEARS -> productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue() * CommonUtil.DAYS_IN_YEAR;
            };

            log.info("gracePeriod: {loan details}",  productResponseDto.getResponseData().getChargeAndTaxResponse().getGracePeriodValue());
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


        LoanRepaymentScheduleResponseDto loanRepaymentScheduleResponseDto =  generateLoanRepaymentDetails(loan);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService, "",""
                ,LocalDateTime.now(),"retrieve-repayment-schedule",changedFields.toString(), CommonUtil.safeUUIDConverter(loanId), "", "", httpServletRequest, token, userProfile);
        //log.info("LoanRepaymentScheduleService | getLoanRepaymentScheduleList | AuditLog Response: {}", new Gson().toJson(responseDto));
        return loanRepaymentScheduleResponseDto;
    }

    public LoanRepaymentScheduleResponseDto generateLoanRepaymentDetails(LoanModel loan) {

        List<LoanRepaymentScheduleModel> rawLoanSchedule = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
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

        int daysInArrears = 0;
        int daysInLatePayments = 0;

        for (LoanRepaymentScheduleModel loanRepaymentScheduleModel : rawLoanSchedule) {


            totalPrincipal = loanRepaymentScheduleModel.getPrincipal() != null ? loanRepaymentScheduleModel.getPrincipal().add(totalPrincipal) : totalPrincipal;
            totalInterest = loanRepaymentScheduleModel.getInterest() != null ? loanRepaymentScheduleModel.getInterest().add(totalInterest) : totalInterest;
            totalAccuredInterest = loanRepaymentScheduleModel.getInterestAccrued() != null ? loanRepaymentScheduleModel.getInterestAccrued().add(totalAccuredInterest) : totalAccuredInterest;
            totalFees = loanRepaymentScheduleModel.getFees() != null ? loanRepaymentScheduleModel.getFees().add(totalFees): totalFees;
            totalPaidPrincipal = loanRepaymentScheduleModel.getPrincipalPaid() != null ? loanRepaymentScheduleModel.getPrincipalPaid().add(totalPaidPrincipal) : totalPaidPrincipal;
            totalPaidInterest = loanRepaymentScheduleModel.getInterestPaid() != null ? loanRepaymentScheduleModel.getInterestPaid().add(totalPaidInterest) : totalPaidInterest;
            totalPaidFees = loanRepaymentScheduleModel.getFeesPaid() != null ? loanRepaymentScheduleModel.getFeesPaid().add(totalPaidFees) : totalPaidFees;
            totalAccuredPenalty = loanRepaymentScheduleModel.getPenaltyAccrued() != null ? loanRepaymentScheduleModel.getPenaltyAccrued().add(totalAccuredPenalty) : totalAccuredPenalty;
            totalLoanRepaymentAmount = loanRepaymentScheduleModel.getTotalAmount() != null ? loanRepaymentScheduleModel.getTotalAmount().add(totalLoanRepaymentAmount) : totalLoanRepaymentAmount;

            if(loanRepaymentScheduleModel.getPaymentStatus().equals(LoanRepaymentStatus.PARTIALLY_PAID)){
                daysInArrears += ChronoUnit.DAYS.between(loanRepaymentScheduleModel.getDueDate(), LocalDateTime.now());
                totalPastDueObligationAmount =  getTotalAmountOfPastDueObligation(loanRepaymentScheduleModel).add(totalPastDueObligationAmount);
            } else if (loanRepaymentScheduleModel.getPaymentStatus().equals(LoanRepaymentStatus.PAID) &&
                    loanRepaymentScheduleModel.getDueDate().compareTo(loanRepaymentScheduleModel.getDateFullyPaid()) < 0 ) {
                daysInArrears += ChronoUnit.DAYS.between(loanRepaymentScheduleModel.getDueDate(), loanRepaymentScheduleModel.getDateFullyPaid());
            }

            if(loanRepaymentScheduleModel.getPaymentStatus().equals(LoanRepaymentStatus.LATE)){
                daysInLatePayments += ChronoUnit.DAYS.between(loanRepaymentScheduleModel.getGracePeriod(), LocalDateTime.now());
                totalPastDueObligationAmount =  getTotalAmountOfPastDueObligation(loanRepaymentScheduleModel).add(totalPastDueObligationAmount);
            } else if (loanRepaymentScheduleModel.getPaymentStatus().equals(LoanRepaymentStatus.PAID) &&
                    loanRepaymentScheduleModel.getGracePeriod() != null &&
                    loanRepaymentScheduleModel.getGracePeriod().compareTo(loanRepaymentScheduleModel.getDateFullyPaid()) < 0 ) {
                daysInLatePayments += ChronoUnit.DAYS.between(loanRepaymentScheduleModel.getGracePeriod(), loanRepaymentScheduleModel.getDateFullyPaid());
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
            loanRepaymentScheduleDto.setOpeningPrincialBalance(loanRepaymentScheduleModel.getOpeningPrincipalBalance());
            loanRepaymentScheduleDto.setOutstandingPrincialBalance(loanRepaymentScheduleModel.getOutstandingPrincipalBalance());

            loanRepaymentScheduleDtoList.add(loanRepaymentScheduleDto);
        }


        totalOutstandingPrincipal = totalPrincipal.subtract(totalPaidPrincipal);
        totalOutstandingInterest = totalInterest.subtract(totalPaidInterest);

        LoanRepaymentScheduleResponseDto loanRepaymentScheduleResponseDto = new LoanRepaymentScheduleResponseDto();
        loanRepaymentScheduleResponseDto.setTotalAccuredInterest( roundBigDecimalAmount(totalAccuredInterest));
        loanRepaymentScheduleResponseDto.setTotalFees(roundBigDecimalAmount(totalFees));
        loanRepaymentScheduleResponseDto.setTotalPaidPrincipal(roundBigDecimalAmount(totalPaidPrincipal));
        loanRepaymentScheduleResponseDto.setTotalPaidInterest(roundBigDecimalAmount(totalPaidInterest));
        loanRepaymentScheduleResponseDto.setTotalPaidFees(roundBigDecimalAmount(totalPaidFees));
        loanRepaymentScheduleResponseDto.setTotalOutstandingPrincipal(roundBigDecimalAmount(totalOutstandingPrincipal));
        loanRepaymentScheduleResponseDto.setTotalOutstandingInterest(roundBigDecimalAmount(totalOutstandingInterest));
        loanRepaymentScheduleResponseDto.setTotalOutstandingLoanAmount(roundBigDecimalAmount(totalOutstandingPrincipal.add(totalFees).add(totalAccuredInterest).add(totalAccuredPenalty)));
        loanRepaymentScheduleResponseDto.setTotalOutstandingFees(roundBigDecimalAmount(totalOutstandingFees));
        loanRepaymentScheduleResponseDto.setTotalAccuredPenalty(roundBigDecimalAmount(totalAccuredPenalty));
        loanRepaymentScheduleResponseDto.setTotalLoanRepaymentAmount(roundBigDecimalAmount(totalLoanRepaymentAmount));
        loanRepaymentScheduleResponseDto.setDaysInArrears(daysInArrears);
        loanRepaymentScheduleResponseDto.setDaysInLatePayments(daysInLatePayments);
        loanRepaymentScheduleResponseDto.setPastDueObligationAmount(totalPastDueObligationAmount);
        loanRepaymentScheduleResponseDto.setSchedule(loanRepaymentScheduleDtoList);
        loanRepaymentScheduleResponseDto.setGracePeriod(loan.getIsGraceReq() ? String.format("%s %s",loan.getGraceValue(), loan.getGracePeriod().name()) : "0 DAYS");

        return loanRepaymentScheduleResponseDto;
    }

    private BigDecimal getTotalAmountOfPastDueObligation(LoanRepaymentScheduleModel loanRepaymentScheduleModel) {
        BigDecimal totalPastDueObligation = BigDecimal.ZERO;

        totalPastDueObligation = loanRepaymentScheduleModel.getPrincipal().subtract(loanRepaymentScheduleModel.getPrincipalPaid()).add(totalPastDueObligation);
        totalPastDueObligation = loanRepaymentScheduleModel.getInterest().subtract(loanRepaymentScheduleModel.getInterestPaid()).add(totalPastDueObligation);
        totalPastDueObligation = loanRepaymentScheduleModel.getFees().subtract(loanRepaymentScheduleModel.getFeesPaid()).add(totalPastDueObligation);
        totalPastDueObligation = loanRepaymentScheduleModel.getPenalty().subtract(loanRepaymentScheduleModel.getPenaltyPaid()).add(totalPastDueObligation);
        return totalPastDueObligation;
    }

    private static int convertLoanTenorToRepaymentFrequencyPeriod(LoanRepaymentFrequency loanRepaymentFrequency,
                                                                  LoanTenorPeriod loanTenorPeriod, int tenorValue, LoanModel loanDetails) {
        // Calculate effective interest rate
        log.info("loanRepaymentFrequency: {}", loanRepaymentFrequency);
        log.info("loanTenorPeriod: {}", loanTenorPeriod);
        log.info("tenorValue: {}", tenorValue);

        int tenorInRepaymentFrequencyPeriod = 0;

        switch(loanTenorPeriod) {
            case HOURS -> {
                switch (loanRepaymentFrequency) {
                    case DAILY ->  tenorInRepaymentFrequencyPeriod = tenorValue / CommonUtil.HOURS_IN_DAY;
                    case WEEKLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_WEEK * CommonUtil.HOURS_IN_DAY);
                    case MONTHLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_MONTH *CommonUtil.HOURS_IN_DAY);
                    case QUARTERLY ->  tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER * CommonUtil.HOURS_IN_DAY);
                    case BI_ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_MONTH *  CommonUtil.MONTHS_IN_HALF_YEAR * CommonUtil.HOURS_IN_DAY);
                    case ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR * CommonUtil.HOURS_IN_DAY);
                    case CUSTOM -> tenorInRepaymentFrequencyPeriod  = tenorValue * convertCustomTenorToDays(loanDetails.getCustomTenorDuration()) * loanDetails.getCustomTenor() / (CommonUtil.HOURS_IN_DAY);
                }
            }
            case DAYS -> {
                switch (loanRepaymentFrequency) {
                    case DAILY ->  tenorInRepaymentFrequencyPeriod = tenorValue;
                    case WEEKLY -> tenorInRepaymentFrequencyPeriod = tenorValue / CommonUtil.DAYS_IN_WEEK;
                    case MONTHLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH);
                    case QUARTERLY ->  tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                    case BI_ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH *  CommonUtil.MONTHS_IN_HALF_YEAR);
                    case ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.DAYS_IN_WEEK * CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    case CUSTOM -> tenorInRepaymentFrequencyPeriod  = tenorValue / (convertCustomTenorToDays(loanDetails.getCustomTenorDuration()) * loanDetails.getCustomTenor());
                }
            }
            case WEEKS -> {
                switch (loanRepaymentFrequency) {
                    case DAILY ->  tenorInRepaymentFrequencyPeriod = tenorValue * CommonUtil.DAYS_IN_WEEK;
                    case WEEKLY -> tenorInRepaymentFrequencyPeriod = tenorValue;
                    case MONTHLY -> tenorInRepaymentFrequencyPeriod = tenorValue / CommonUtil.WEEKS_IN_MONTH;
                    case QUARTERLY ->  tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_QUARTER);
                    case BI_ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.WEEKS_IN_MONTH *  CommonUtil.MONTHS_IN_HALF_YEAR);
                    case ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue / (CommonUtil.WEEKS_IN_MONTH * CommonUtil.MONTHS_IN_YEAR);
                    case CUSTOM -> tenorInRepaymentFrequencyPeriod  = (tenorValue  * CommonUtil.DAYS_IN_WEEK) / (convertCustomTenorToDays(loanDetails.getCustomTenorDuration()) * loanDetails.getCustomTenor());
                }
            }
            case MONTHS -> {
                switch (loanRepaymentFrequency) {
                    case DAILY ->  tenorInRepaymentFrequencyPeriod = tenorValue * CommonUtil.DAYS_IN_MONTH;
                    case WEEKLY -> tenorInRepaymentFrequencyPeriod = tenorValue * CommonUtil.WEEKS_IN_MONTH;
                    case MONTHLY -> tenorInRepaymentFrequencyPeriod = tenorValue;
                    case QUARTERLY ->  tenorInRepaymentFrequencyPeriod = tenorValue / CommonUtil.MONTHS_IN_QUARTER;
                    case BI_ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue /CommonUtil.MONTHS_IN_HALF_YEAR;
                    case ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue / CommonUtil.MONTHS_IN_YEAR;
                    case CUSTOM -> tenorInRepaymentFrequencyPeriod  = (tenorValue * CommonUtil.DAYS_IN_MONTH) / (convertCustomTenorToDays(loanDetails.getCustomTenorDuration()) * loanDetails.getCustomTenor());

                }
            }
            case YEARS -> {
                switch (loanRepaymentFrequency) {
                    case DAILY ->  tenorInRepaymentFrequencyPeriod = tenorValue * CommonUtil.DAYS_IN_YEAR;
                    case WEEKLY -> tenorInRepaymentFrequencyPeriod = tenorValue * CommonUtil.WEEKS_IN_YEAR;
                    case MONTHLY -> tenorInRepaymentFrequencyPeriod = tenorValue * CommonUtil.MONTHS_IN_YEAR;
                    case QUARTERLY ->  tenorInRepaymentFrequencyPeriod = tenorValue / CommonUtil.QUARTERS_IN_YEAR;
                    case BI_ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue /CommonUtil.HALFS_IN_YEAR;
                    case ANNUALLY -> tenorInRepaymentFrequencyPeriod = tenorValue;
                    case CUSTOM -> tenorInRepaymentFrequencyPeriod  = (tenorValue * CommonUtil.DAYS_IN_YEAR)/ convertCustomTenorToDays(loanDetails.getCustomTenorDuration()) * loanDetails.getCustomTenor();
                }
            }
        }

        log.info("final tenor: {}", tenorInRepaymentFrequencyPeriod);
        return tenorInRepaymentFrequencyPeriod;
    }

    private void updateLoanRepaymentSchedule(UUID loanId, LoanRepaymentScheduleDto[] loanRepaymentSchedule, LoanModel loanDetails, LocalDate startDate, boolean isPartLiquidation) {


            // get all accured interest
            if(isPartLiquidation){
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
                loanRepaymentScheduleModel.setOutstandingPrincipalBalance(LoanRepaymentScheduleDto.getOutstandingPrincialBalance());
                loanRepaymentScheduleModel.setInterestAccrued(LoanRepaymentScheduleDto.getAccuredInterest());
                this.loanRepaymentScheduleRepository.save(loanRepaymentScheduleModel);

                if(loanDetails.getIsMoratoriumReq()){
                    loanDetails.setMoratoriumExpiryDate(startDate);
                    this.loanRepository.save(loanDetails);
                }
        }

    }

    private LocalDateTime getRepayemntDueDate(LoanModel loanDetails, int i, LocalDate repaymentDate) {

        return switch (loanDetails.getRepaymentFrequency()) {
            case DAILY ->  Date.valueOf(repaymentDate.plusDays(i)).toLocalDate().atStartOfDay();
            case WEEKLY -> Date.valueOf(repaymentDate.plusWeeks(i)).toLocalDate().atStartOfDay();
            case MONTHLY -> Date.valueOf(repaymentDate.plusMonths(i)).toLocalDate().atStartOfDay();
            case QUARTERLY -> Date.valueOf(repaymentDate.plusMonths(i * 3L)).toLocalDate().atStartOfDay();
            case BI_ANNUALLY -> Date.valueOf(repaymentDate.plusMonths(i * 6L)).toLocalDate().atStartOfDay();
            case ANNUALLY -> Date.valueOf(repaymentDate.plusYears(i)).toLocalDate().atStartOfDay();
            case CUSTOM -> Date.valueOf(repaymentDate.plusDays((long) i * CommonUtil.convertCustomTenorToDays(loanDetails.getCustomTenorDuration()) * loanDetails.getCustomTenor())).toLocalDate().atStartOfDay();
        };
    }

}

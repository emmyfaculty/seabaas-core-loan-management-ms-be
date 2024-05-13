package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.audit.AuditLogPublisherService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.RepaymentDateDto;
import com.bazaratech.seabaas.dto.response.LoanRepaymentScheduleResponseDto;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanScheduleType;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.TempLoanModel;
import com.bazaratech.seabaas.model.TempLoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.TempLoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.TempLoanRepository;
import com.bazaratech.seabaas.util.SystemsAuditUtil;
import com.google.gson.Gson;
import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class LoanRepaymentScheduleService {
    private final static Logger log = LoggerFactory.getLogger(LoanRepaymentScheduleService.class);
    private final LoanRepository loanRepository;
    private final TempLoanRepository tempLoanRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final TempLoanRepaymentScheduleRepository tempLoanRepaymentScheduleRepository;
    LocalDateTime startTime = LocalDateTime.now();
    private final SystemsAuditUtil systemsAuditUtil;
    private final AuditLogPublisherService auditLogPublisherService;
    DecimalFormat decimalFormat = new DecimalFormat("##.00");

    @Autowired
    public LoanRepaymentScheduleService(LoanRepository loanRepository,
                                        LoanRepaymentScheduleRepository loanRepaymentScheduleRepository, SystemsAuditUtil systemsAuditUtil, AuditLogPublisherService auditLogPublisherService, TempLoanRepaymentScheduleRepository tempLoanRepaymentScheduleRepository, TempLoanRepository tempLoanRepository) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
        this.systemsAuditUtil = systemsAuditUtil;
        this.auditLogPublisherService = auditLogPublisherService;
        this.tempLoanRepaymentScheduleRepository = tempLoanRepaymentScheduleRepository;
        this.tempLoanRepository = tempLoanRepository;
    }


    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(UUID loanId, String token,
                                                                    HttpServletRequest httpServletRequest, UserProfileDto userProfile, LoanScheduleType loanScheduleType) {

        startTime = LocalDateTime.now();

        Optional<LoanModel> loanOptional = null;
    

        if (loanScheduleType == LoanScheduleType.TEMP) {
            loanOptional = Optional.of(tempLoanRepository.findByLoanId(loanId))
                    .orElseThrow(() -> new BadRequestException("Loan not found"));
        } else {
            loanOptional = Optional.of(loanRepository.findById(loanId))
                    .orElseThrow(() -> new BadRequestException("Loan not found"));
        }



        if (loanOptional.isPresent()) {

            LoanModel loanDetails = loanOptional.get();

            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null
                    || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            // calculate interest on the loan
            double totalInterestOnLoan = 0.0;
            double periodicRepaymentAmount = 0.0;
            double loanPrincipal = 0.0; // loan principal declared here

            EffectiveLoanDetailsDto effectiveInterestRatePerPeriod = getEffectiveLoanDetails(loanDetails);
            RepaymentDateDto repaymentDateDto = calculateFirstRepaymentDate(loanDetails,
                    effectiveInterestRatePerPeriod.getTenor());
            LoanRepaymentScheduleDto[] finalLoanSchedule = new LoanRepaymentScheduleDto[repaymentDateDto
                    .getRemainTenure()];

            // calculate loan principal by factoring in equity contribution
            // TODO: refactor this to a method to use the isEquityContribution flag once done from frontend 
            if (loanDetails.getEquityContribution() != null) {
                loanPrincipal = loanDetails.getPrincipal().doubleValue() - (loanDetails.getPrincipal().doubleValue()
                        * (loanDetails.getEquityContribution().doubleValue() / 100));
            } else {
                loanPrincipal = loanDetails.getPrincipal().doubleValue();
            }

            if (loanPrincipal <= 0) {
                throw new BadRequestException("Invalid loan principal: Principal cannot be less than or equal to 0.0");
            }

            if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {

                double installmentInterest = 0.0;
                double installmentPrincipal = 0.0;
                double outstandingPrincipal = loanPrincipal;

                if(effectiveInterestRatePerPeriod.getRate()==0.0 ){
                    periodicRepaymentAmount = outstandingPrincipal / repaymentDateDto.getRemainTenure();
                } else {
                    periodicRepaymentAmount = outstandingPrincipal
                        * (effectiveInterestRatePerPeriod.getRate() * Math.pow(
                                (1 + effectiveInterestRatePerPeriod.getRate()), repaymentDateDto.getRemainTenure()))
                        / (Math.pow((1 + effectiveInterestRatePerPeriod.getRate()), repaymentDateDto.getRemainTenure())
                                - 1);
                }
                
                int graceperiodAddition = getGracePeriodInDays(loanDetails); // get grace period in days
                LocalDate repaymentDate = LocalDate.parse(repaymentDateDto.getStartDate());

                for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {

                    log.info("outstandingPrincipal: {}", outstandingPrincipal);
                    log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getRate());

                    LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                    LocalDateTime dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);

                    // set opening principal balance before repayment.
                    nextLoanSchedule
                            .setOpeningPrincialBalance(Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                    if(effectiveInterestRatePerPeriod.getRate()==0.0 ){
                        installmentInterest = 0.0;
                        installmentPrincipal = periodicRepaymentAmount;
                        outstandingPrincipal = outstandingPrincipal - installmentPrincipal;
                    } else {
                        installmentInterest = outstandingPrincipal * effectiveInterestRatePerPeriod.getRate();
                        installmentPrincipal = periodicRepaymentAmount - installmentInterest;
                        outstandingPrincipal = outstandingPrincipal - installmentPrincipal;
                    }

                    // set balance principal after repayment.
                    nextLoanSchedule.setOutstandingPrincialBalance(
                            Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                    log.info("periodicRepaymentAmount: {}", periodicRepaymentAmount);
                    log.info("installmentInterest: {}", installmentInterest);

                    nextLoanSchedule.setDueDate(dueDate);
                    nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));

                    nextLoanSchedule.setTotalAmount(Double.parseDouble(decimalFormat.format(periodicRepaymentAmount)));
                    nextLoanSchedule.setPrincipal(Double.parseDouble(decimalFormat.format(installmentPrincipal)));
                    nextLoanSchedule.setInterest(Double.parseDouble(decimalFormat.format(installmentInterest)));

                    nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                    nextLoanSchedule.setCreatedBy(String.format("%s %s",userProfile.getFirstname(), userProfile.getLastname()));
                    nextLoanSchedule.setCreatedById(userProfile.getId());
                    nextLoanSchedule.setDateCreated(LocalDateTime.now());
                    nextLoanSchedule.setLastModifiedBy(userProfile.getEmail());
                    nextLoanSchedule.setLastModifiedById(userProfile.getId());
                    nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                    nextLoanSchedule.setLoanId(loanId);
                    nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                    nextLoanSchedule.setTenantId(userProfile.getTenant_id());

                    log.info("array count: {}", i);
                    finalLoanSchedule[i] = nextLoanSchedule;
                }

            } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {


                if(effectiveInterestRatePerPeriod.getRate()==0.0 ){
                    totalInterestOnLoan = 0.0;
                } else {
                    totalInterestOnLoan = effectiveInterestRatePerPeriod.getRate() * loanPrincipal
                            * effectiveInterestRatePerPeriod.getTenor();
                }

                log.info("outstandingPrincipal: {}", loanPrincipal);
                log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getRate());
                log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenor());
                log.info("totalInterestOnLoan: {}", totalInterestOnLoan);

                periodicRepaymentAmount = (loanPrincipal + totalInterestOnLoan) / repaymentDateDto.getRemainTenure();
                Double outstandingPrincipal = loanPrincipal;
                Double installmentPrincipal = loanPrincipal / repaymentDateDto.getRemainTenure();
                Double installmentInterest = totalInterestOnLoan / repaymentDateDto.getRemainTenure();
                int graceperiodAddition = getGracePeriodInDays(loanDetails); // get grace period in days

                log.info("periodicRepaymentAmount: {}", periodicRepaymentAmount);

                for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {
                    LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                    LocalDate repaymentDate = LocalDate.parse(repaymentDateDto.getStartDate());
                    LocalDateTime dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);

                    nextLoanSchedule.setDueDate(dueDate);
                    nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));

                    nextLoanSchedule.setTotalAmount(Double.parseDouble(decimalFormat.format(periodicRepaymentAmount)));
                    nextLoanSchedule.setPrincipal(Double.parseDouble(decimalFormat.format(installmentPrincipal)));
                    nextLoanSchedule.setInterest(Double.parseDouble(decimalFormat.format(installmentInterest)));
                    nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                    nextLoanSchedule.setCreatedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                    nextLoanSchedule.setCreatedById(userProfile.getId());
                    nextLoanSchedule.setDateCreated(LocalDateTime.now());
                    nextLoanSchedule.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                    nextLoanSchedule.setLastModifiedById(userProfile.getId());
                    nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                    nextLoanSchedule.setLoanId(loanId);
                    nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                    nextLoanSchedule.setTenantId("tenant-id");

                    // set opening principal balance before repayment.
                    nextLoanSchedule
                            .setOpeningPrincialBalance(Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                    outstandingPrincipal = outstandingPrincipal - installmentPrincipal;

                    // set balance principal after repayment.
                    nextLoanSchedule.setOutstandingPrincialBalance(
                            Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                    finalLoanSchedule[i] = nextLoanSchedule;
                }

            } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {

                totalInterestOnLoan = effectiveInterestRatePerPeriod.getRate() * loanPrincipal
                        * effectiveInterestRatePerPeriod.getTenor();

                
                if(effectiveInterestRatePerPeriod.getRate()==0.0 ){
                    totalInterestOnLoan = 0.0;
                } else {
                    totalInterestOnLoan = effectiveInterestRatePerPeriod.getRate() * loanPrincipal
                                    * effectiveInterestRatePerPeriod.getTenor();
                }
                

                log.info("outstandingPrincipal: {}", loanPrincipal);
                log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getRate());
                log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenor());
                log.info("totalInterestOnLoan: {}", totalInterestOnLoan);

                Double princpalPerSchedule = 0.0; // no principal is paid until the end of the loan tenor for bullet
                                                  // repayment
                Double outstandingPrincipal = loanPrincipal;
                periodicRepaymentAmount = totalInterestOnLoan / repaymentDateDto.getRemainTenure();
                int graceperiodAddition = getGracePeriodInDays(loanDetails); // get grace period in days

                for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {
                    LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                    LocalDate repaymentDate = LocalDate.parse(repaymentDateDto.getStartDate());
                    LocalDateTime dueDate = getRepayemntDueDate(loanDetails, i + 1, repaymentDate);

                    if (i == repaymentDateDto.getRemainTenure() - 1) {
                        periodicRepaymentAmount = periodicRepaymentAmount + loanPrincipal;
                        princpalPerSchedule = loanPrincipal;
                        outstandingPrincipal = 0.0;
                    }

                    nextLoanSchedule
                            .setOpeningPrincialBalance(Double.parseDouble(decimalFormat.format(princpalPerSchedule)));
                    nextLoanSchedule.setOutstandingPrincialBalance(
                            Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                    nextLoanSchedule.setDueDate(dueDate);
                    assert dueDate != null;
                    nextLoanSchedule.setGracePeriod(dueDate.plusDays(graceperiodAddition));

                    nextLoanSchedule.setTotalAmount(Double.parseDouble(decimalFormat.format(periodicRepaymentAmount)));
                    nextLoanSchedule.setPrincipal(Double.parseDouble(decimalFormat.format(princpalPerSchedule)));
                    nextLoanSchedule.setInterest(Double.parseDouble(
                            decimalFormat.format(totalInterestOnLoan / repaymentDateDto.getRemainTenure())));
                    nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                    nextLoanSchedule.setCreatedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                    nextLoanSchedule.setCreatedById(userProfile.getId());
                    nextLoanSchedule.setDateCreated(LocalDateTime.now());
                    nextLoanSchedule.setLastModifiedBy(String.format("%s %s",userProfile.getFirstname(),userProfile.getLastname()));
                    nextLoanSchedule.setLastModifiedById(userProfile.getId());
                    nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                    nextLoanSchedule.setLoanId(loanId);
                    nextLoanSchedule.setCurrency(loanDetails.getCurrency());
                    nextLoanSchedule.setTenantId(userProfile.getTenant_id());

                    finalLoanSchedule[i] = nextLoanSchedule;
                }
            } else {
                systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, loanId.toString(),""
                        ,startTime,"generate-repayment-schedule");
                throw new BadRequestException("Invalid loan repayment pattern");
            }

            systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, loanId.toString(),""
                    ,startTime,"generate-repayment-schedule");
            updateLoanRepaymentSchedule(loanId, finalLoanSchedule, loanScheduleType);
            return finalLoanSchedule;

        } else {
            systemsAuditUtil.populateUnsuccessfulCall(auditLogPublisherService,token,userProfile,httpServletRequest, "",""
                    ,startTime,"generate-repayment-schedule");
            throw new BadRequestException("Loan with loan ID " + loanId + " not found");
        }
    }

    private RepaymentDateDto calculateFirstRepaymentDate(LoanModel loanDetails, int effectiveTenor) {
        String starDate = LocalDate.now().toString();
        int remainTenure = effectiveTenor;
        int moratoriumTenor = loanDetails.getMoratoriumValue();

        if (loanDetails.getIsMoratoriumReq()) {

            if (loanDetails.getMoratoriumValue() > 0) {
                if (loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.DAYS)) {
                    if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)) {
                        moratoriumTenor = moratoriumTenor / 7;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4 * 3);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4 * 6);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4 * 12);
                    }

                    starDate = Date.valueOf(LocalDate.now().plusDays(moratoriumTenor)).toString();

                } else if (loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.WEEKS)) {
                    if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)) {
                        moratoriumTenor = moratoriumTenor * 7;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4 * 3);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4 * 6);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor / (7 * 4 * 12);
                    }

                    starDate = Date.valueOf(LocalDate.now().plusWeeks(moratoriumTenor)).toString();

                } else if (loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.MONTHS)) {
                    if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)) {
                        moratoriumTenor = moratoriumTenor * (7 * 4);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)) {
                        moratoriumTenor = moratoriumTenor * 4;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)) {
                        moratoriumTenor = moratoriumTenor;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)) {
                        moratoriumTenor = moratoriumTenor / 3;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor / 6;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor / 12;
                    }

                    starDate = Date.valueOf(LocalDate.now().plusMonths(moratoriumTenor)).toString();

                } else if (loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.YEARS)) {
                    if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)) {
                        moratoriumTenor = moratoriumTenor * (7 * 4 * 12);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)) {
                        moratoriumTenor = moratoriumTenor * (4 * 12);
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)) {
                        moratoriumTenor = moratoriumTenor * 12;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)) {
                        moratoriumTenor = moratoriumTenor * 4;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor * 2;
                    } else if (loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)) {
                        moratoriumTenor = moratoriumTenor;
                    }

                    starDate = Date.valueOf(LocalDate.now().plusYears(loanDetails.getMoratoriumValue())).toString();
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

        RepaymentDateDto repaymentDateDto = new RepaymentDateDto();
        repaymentDateDto.setStartDate(starDate);
        repaymentDateDto.setRemainTenure(remainTenure);
        return repaymentDateDto;

    }

    public static EffectiveLoanDetailsDto getEffectiveLoanDetails(LoanModel loanDetails) {
        double rate = 0.0;
        int tenor = 0;
        double denominator = 0.0;
        
            if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.DAILY)) {
                tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.DAILY,
                        loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
                denominator = 100 * 365;
            } else if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.WEEKLY)) {
                tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.WEEKLY,
                        loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
                denominator = 100 * 52;
            } else if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.MONTHLY)) {
                tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.MONTHLY,
                        loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
                denominator = 100 * 12;
            } else if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.QUARTERLY)) {
                tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.QUARTERLY,
                        loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
                denominator = 100 * 4;
            } else if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.BI_ANNUALLY,
                        loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
                denominator = 100 * 2;
            } else if (loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.ANNUALLY)) {
                tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.ANNUALLY,
                        loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
                denominator = 100;
            }

            if(loanDetails.getInterestRate() != 0.0 || loanDetails.getInterestRate() != null){ 
                rate = (double) loanDetails.getInterestRate() / denominator;
            }

        

        EffectiveLoanDetailsDto effectiveLoanDetails = new EffectiveLoanDetailsDto();
        effectiveLoanDetails.setRate(rate);
        effectiveLoanDetails.setTenor(tenor);
        return effectiveLoanDetails;
    }

    public static int getGracePeriodInDays(LoanModel loanDetails) {
        int gracePeriod = 0;

        if (loanDetails.getIsGraceReq()) {
            if (loanDetails.getGracePeriod().equals(LoanTenorPeriod.DAYS)) {
                gracePeriod = loanDetails.getGraceValue();
            } else if (loanDetails.getGracePeriod().equals(LoanTenorPeriod.WEEKS)) {
                gracePeriod = loanDetails.getGraceValue() * 7;
            } else if (loanDetails.getGracePeriod().equals(LoanTenorPeriod.MONTHS)) {
                gracePeriod = loanDetails.getGraceValue() * 30;
            } else if (loanDetails.getGracePeriod().equals(LoanTenorPeriod.YEARS)) {
                gracePeriod = loanDetails.getGraceValue() * 365;
            }
        }
        log.info("gracePeriod: {}", gracePeriod);
        log.info("gracePeriod: {loan details}", loanDetails.getGracePeriod());
        return gracePeriod;
    }

    public LoanRepaymentScheduleResponseDto getLoanRepaymentScheduleList(UUID loanId,
                                                                         String token, HttpServletRequest httpServletRequest, UserProfileDto userProfile) {
        LoanModel loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan for loanId: " + loanId + " not found"));


        LoanRepaymentScheduleResponseDto loanRepaymentScheduleResponseDto =  generateLoanRepaymentDetails(loan);
        systemsAuditUtil.populateSuccessCall(auditLogPublisherService,token,userProfile,httpServletRequest, "",""
                ,startTime,"retrieve-repayment-schedule");
        //log.info("LoanRepaymentScheduleService | getLoanRepaymentScheduleList | AuditLog Response: {}", new Gson().toJson(responseDto));
        return loanRepaymentScheduleResponseDto;
    }

    public LoanRepaymentScheduleResponseDto generateLoanRepaymentDetails(LoanModel loan) {

        startTime = LocalDateTime.now();

        List<LoanRepaymentScheduleModel> rawLoanSchedule = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());
        List<LoanRepaymentScheduleDto> loanRepaymentScheduleDtoList = new ArrayList<LoanRepaymentScheduleDto>();
        Double openingPrincialBalance = loan.getPrincipal().doubleValue();

        double totalAccuredInterest = 0.0;
        double totalFees = 0.0;
        double totalPaidPrincipal = 0.0;
        double totalPaidInterest = 0.0;
        double totalPaidFees = 0.0;
        double totalOutstandingPrincipal = 0.0;
        double totalOutstandingInterest = 0.0;
        double totalOutstandingFees = 0.0;
        double totalAccuredPenalty = 0.0;
        double totalLoanRepaymentAmount = 0.0;

        int daysInArrears = 0;

        for (LoanRepaymentScheduleModel loanRepaymentScheduleModel : rawLoanSchedule) {
            totalAccuredInterest += loanRepaymentScheduleModel.getInterestAccrued() == null ? 0 : loanRepaymentScheduleModel.getInterestAccrued();
            totalFees += loanRepaymentScheduleModel.getFees() == null ? 0 : loanRepaymentScheduleModel.getFees();
            totalPaidPrincipal += loanRepaymentScheduleModel.getPrincipalPaid() == null ? 0 : loanRepaymentScheduleModel.getPrincipalPaid();
            totalPaidInterest += loanRepaymentScheduleModel.getInterestPaid() == null ? 0 : loanRepaymentScheduleModel.getInterestPaid();
            totalPaidFees += loanRepaymentScheduleModel.getFeesPaid() == null ? 0 : loanRepaymentScheduleModel.getFeesPaid();
            totalOutstandingPrincipal += loanRepaymentScheduleModel.getPrincipal() == null ? 0 : loanRepaymentScheduleModel.getPrincipal();
            totalOutstandingInterest += loanRepaymentScheduleModel.getInterest() == null ? 0 : loanRepaymentScheduleModel.getInterest();
            totalAccuredPenalty += loanRepaymentScheduleModel.getPenaltyAccrued() == null ? 0 : loanRepaymentScheduleModel.getPenaltyAccrued();
            totalLoanRepaymentAmount += loanRepaymentScheduleModel.getTotalAmount() == null ? 0 : loanRepaymentScheduleModel.getTotalAmount();

            if(daysInArrears < loanRepaymentScheduleModel.getDueDate().compareTo(LocalDateTime.now())){
                daysInArrears = loanRepaymentScheduleModel.getDueDate().compareTo(LocalDateTime.now());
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
            loanRepaymentScheduleDto.setOpeningPrincialBalance(Double.parseDouble(decimalFormat.format(openingPrincialBalance)));

            double closingPrincialBalance = Double.parseDouble(decimalFormat.format(openingPrincialBalance)) - loanRepaymentScheduleModel.getPrincipal();
            openingPrincialBalance = closingPrincialBalance;
            loanRepaymentScheduleDto.setOutstandingPrincialBalance(Double.parseDouble(decimalFormat.format(closingPrincialBalance)));

            loanRepaymentScheduleDtoList.add(loanRepaymentScheduleDto);
        }


        LoanRepaymentScheduleResponseDto loanRepaymentScheduleResponseDto = new LoanRepaymentScheduleResponseDto();
        loanRepaymentScheduleResponseDto.setTotalAccuredInterest(Double.parseDouble(decimalFormat.format(totalAccuredInterest)));
        loanRepaymentScheduleResponseDto.setTotalFees(Double.parseDouble(decimalFormat.format(totalFees)));
        loanRepaymentScheduleResponseDto.setTotalPaidPrincipal(Double.parseDouble(decimalFormat.format(totalPaidPrincipal)));
        loanRepaymentScheduleResponseDto.setTotalPaidInterest(Double.parseDouble(decimalFormat.format(totalPaidInterest)));
        loanRepaymentScheduleResponseDto.setTotalPaidFees(Double.parseDouble(decimalFormat.format(totalPaidFees)));
        loanRepaymentScheduleResponseDto.setTotalOutstandingPrincipal(Double.parseDouble(decimalFormat.format(totalOutstandingPrincipal)));
        loanRepaymentScheduleResponseDto.setTotalOutstandingInterest(Double.parseDouble(decimalFormat.format(totalOutstandingInterest)));
        loanRepaymentScheduleResponseDto.setTotalOutstandingLoanAmount(Double.parseDouble(decimalFormat.format(totalOutstandingPrincipal + totalFees + totalAccuredInterest + totalAccuredPenalty)));
        loanRepaymentScheduleResponseDto.setTotalOutstandingFees(Double.parseDouble(decimalFormat.format(totalOutstandingFees)));
        loanRepaymentScheduleResponseDto.setTotalAccuredPenalty(Double.parseDouble(decimalFormat.format(totalAccuredPenalty)));
        loanRepaymentScheduleResponseDto.setTotalLoanRepaymentAmount(Double.parseDouble(decimalFormat.format(totalLoanRepaymentAmount)));
        loanRepaymentScheduleResponseDto.setDaysInArrears(daysInArrears);
        loanRepaymentScheduleResponseDto.setSchedule(loanRepaymentScheduleDtoList);


        return loanRepaymentScheduleResponseDto;
    }

    private static int getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency loanRepaymentFrequency,
            String loanTenorPeriod, int tenorValue) {
        // Calculate effective interest rate
        log.info("loanRepaymentFrequency: {}", loanRepaymentFrequency);
        log.info("loanTenorPeriod: {}", loanTenorPeriod);
        log.info("tenorValue: {}", tenorValue);

        int tenor = 0;
        if (loanTenorPeriod.equals("HOURS")) {
            log.info("here hours");
            if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)) {
                tenor = tenorValue / 24;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)) {
                tenor = tenorValue / (24 * 7);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)) {
                tenor = tenorValue / (24 * 30);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)) {
                tenor = tenorValue / (24 * 30 * 3);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                tenor = tenorValue / (24 * 30 * 6);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)) {
                tenor = tenorValue / (24 * 30 * 12);
            }
        } else if (loanTenorPeriod.equals("DAYS")) {
            log.info("here days");
            if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)) {
                tenor = tenorValue;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)) {
                tenor = tenorValue / (7);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)) {
                tenor = tenorValue / (7 * 4);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)) {
                tenor = tenorValue / (7 * 4 * 3);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                tenor = tenorValue / (7 * 4 * 6);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)) {
                tenor = tenorValue / (7 * 4 * 12);
            }

        } else if (loanTenorPeriod.equals("WEEKS")) {
            log.info("here weeks");
            if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)) {
                tenor = tenorValue * 7;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)) {
                tenor = tenorValue;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)) {
                tenor = tenorValue / 4;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)) {
                tenor = tenorValue / (4 * 3);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                tenor = tenorValue / (4 * 6);
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)) {
                tenor = tenorValue / (4 * 12);
            }

        } else if (loanTenorPeriod.equals("MONTHS")) {
            log.info("here months");
            if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)) {
                tenor = tenorValue * 30;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)) {
                tenor = tenorValue * 4;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)) {
                tenor = tenorValue;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)) {
                tenor = tenorValue / 3;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                tenor = tenorValue / 6;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)) {
                tenor = tenorValue / 12;
            }

        } else if (loanTenorPeriod.equals("YEARS")) {
            log.info("here years");
            if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)) {
                tenor = tenorValue * 365;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)) {
                tenor = tenorValue * 52;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)) {
                tenor = tenorValue * 12;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)) {
                tenor = tenorValue * 4;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)) {
                tenor = tenorValue * 2;
            } else if (loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)) {
                tenor = tenorValue;
            }
        }

        log.info("final tenor: {}", tenor);
        return tenor;
    }

    private void updateLoanRepaymentSchedule(UUID loanId, LoanRepaymentScheduleDto[] loanRepaymentSchedule, LoanScheduleType loanScheduleType ) {

        // empty old loan schedule
        if(loanScheduleType == LoanScheduleType.TEMP){
            this.tempLoanRepaymentScheduleRepository.deleteByLoanId(loanId);
        } else {
            this.loanRepaymentScheduleRepository.deleteByLoanId(loanId);
        }

        for (LoanRepaymentScheduleDto LoanRepaymentScheduleDto : loanRepaymentSchedule) {

            if(loanScheduleType == LoanScheduleType.TEMP) {
                TempLoanRepaymentScheduleModel loanRepaymentScheduleModel = new TempLoanRepaymentScheduleModel();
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
                this.tempLoanRepaymentScheduleRepository.save(loanRepaymentScheduleModel);

            } else {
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
                this.loanRepaymentScheduleRepository.save(loanRepaymentScheduleModel);
            }  

        }

    }

    private LocalDateTime getRepayemntDueDate(LoanModel loanDetails, int i, LocalDate repaymentDate) {

        switch (loanDetails.getRepaymentFrequency().toString()) {
            case "DAILY":
                return Date.valueOf(repaymentDate.plusDays(i)).toLocalDate().atStartOfDay();
            case "WEEKLY":
                return Date.valueOf(repaymentDate.plusWeeks(i)).toLocalDate().atStartOfDay();
            case "MONTHLY":
                return Date.valueOf(repaymentDate.plusMonths(i)).toLocalDate().atStartOfDay();
            case "QUARTERLY":
                return Date.valueOf(repaymentDate.plusMonths(i * 3L)).toLocalDate().atStartOfDay();
            case "BI_ANNUALLY":
                return Date.valueOf(repaymentDate.plusMonths(i * 6L)).toLocalDate().atStartOfDay();
            case "ANNUALLY":
                return Date.valueOf(repaymentDate.plusYears(i)).toLocalDate().atStartOfDay();
        }

        return null;
    }

}

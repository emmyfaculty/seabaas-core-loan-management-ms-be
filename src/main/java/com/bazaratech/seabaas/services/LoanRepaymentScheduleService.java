package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.LoanRepaymentScheduleDto;
import com.bazaratech.seabaas.dto.RepaymentDateDto;
import com.bazaratech.seabaas.dto.request.RequestBodyWrapperDto;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.MoratoriumDuration;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;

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
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;

    @Autowired
    public LoanRepaymentScheduleService(LoanRepository loanRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
    }

    public LoanRepaymentScheduleDto[] generateLoanRepaymentSchedule(UUID loanId, RequestBodyWrapperDto request, HttpServletRequest httpServletRequest) {

        Optional<LoanModel> loanOptional = Optional.of(loanRepository.findById(loanId))
                .orElseThrow(() -> new BadRequestException("Loan not found"));
                
        
        if (loanOptional.isPresent()) {
            LoanModel loanDetails = loanOptional.get();

            if (loanDetails.getRepaymentPattern() == null || loanDetails.getRepaymentFrequency() == null || loanDetails.getTenorValue() == 0 || loanDetails.getTenorPeriod() == null) {
                throw new BadRequestException("Invalid loan repayment pattern, frequency, tenor or tenor value");
            }

            // calculate interest on the loan
            double totalInterestOnLoan = 0.0;
            double periodicRepaymentAmount = 0.0;
            double loanPrincipal = 0.0;
            RepaymentDateDto repaymentDateDto =  calculateFirstRepaymentDate(loanDetails);
            LoanRepaymentScheduleDto[] finalLoanSchedule = new LoanRepaymentScheduleDto[loanDetails.getTenorValue()];
            DecimalFormat decimalFormat = new DecimalFormat("##.00");
            EffectiveLoanDetailsDto effectiveInterestRatePerPeriod = getEffectiveLoanDetails(loanDetails);

            if (loanDetails.getEquityContribution() != null) {
                loanPrincipal = loanDetails.getPrincipal().doubleValue() - ( loanDetails.getPrincipal().doubleValue() * (loanDetails.getEquityContribution().doubleValue() / 100));
            } else {
                loanPrincipal = loanDetails.getPrincipal().doubleValue();
            }

            if(loanPrincipal <= 0){
                throw new BadRequestException("Invalid loan principal: Principal cannot be less than or equal to 0.0");
            }


            if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {

                double installmentInterest = 0.0;
                double installmentPrincipal = 0.0;
                double outstandingPrincipal = loanPrincipal;
                periodicRepaymentAmount = outstandingPrincipal * (effectiveInterestRatePerPeriod.getRate() * Math.pow((1 + effectiveInterestRatePerPeriod.getRate()), loanDetails.getTenorValue())) / (Math.pow((1 + effectiveInterestRatePerPeriod.getRate()), loanDetails.getTenorValue()) - 1);
                    
                    for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {

                        log.info("outstandingPrincipal: {}", outstandingPrincipal);
                        log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getRate());
                        
                        LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();

                        //set opening principal balance before repayment.
                        nextLoanSchedule.setOpeningPrincialBalance(Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                        installmentInterest = outstandingPrincipal * effectiveInterestRatePerPeriod.getRate();
                        installmentPrincipal = periodicRepaymentAmount - installmentInterest;
                        outstandingPrincipal = outstandingPrincipal - installmentPrincipal;

                        //set balance principal after repayment.
                        nextLoanSchedule.setOutstandingPrincialBalance(Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                        log.info("periodicRepaymentAmount: {}", periodicRepaymentAmount);
                        log.info("installmentInterest: {}", installmentInterest);



                        switch(loanDetails.getRepaymentFrequency().toString()){
                            case "DAILY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusDays(i)).toLocalDate().atStartOfDay());
                                break;
                            case "WEEKLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusWeeks(i)).toLocalDate().atStartOfDay());
                                break;
                            case "MONTHLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i)).toLocalDate().atStartOfDay());
                                break;
                            case "QUARTERLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i * 3L)).toLocalDate().atStartOfDay());
                                break;
                            case "BI_ANNUALLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i * 6L)).toLocalDate().atStartOfDay());
                                break;
                            case "ANNUALLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusYears(i)).toLocalDate().atStartOfDay());
                                break;
                        }

                        nextLoanSchedule.setTotalAmount(Double.parseDouble(decimalFormat.format(periodicRepaymentAmount)));
                        nextLoanSchedule.setPrincipal(Double.parseDouble(decimalFormat.format(installmentPrincipal)));
                        nextLoanSchedule.setInterest(Double.parseDouble(decimalFormat.format(installmentInterest)));

                        nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                        nextLoanSchedule.setCreatedBy(request.getPermission().getUser().getUsername());
                        nextLoanSchedule.setCreatedById(request.getPermission().getUser().getId());
                        nextLoanSchedule.setDateCreated(LocalDateTime.now());
                        nextLoanSchedule.setLastModifiedBy(request.getPermission().getUser().getUsername());
                        nextLoanSchedule.setLastModifiedById(request.getPermission().getUser().getId());
                        nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                        nextLoanSchedule.setLoanId(loanId);
                        nextLoanSchedule.setCurrency(loanOptional.get().getCurrency());
                        nextLoanSchedule.setTenantId("tenant-id");


                        finalLoanSchedule[i] = nextLoanSchedule;            
                    }


            } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {
                totalInterestOnLoan = effectiveInterestRatePerPeriod.getRate() * loanPrincipal * effectiveInterestRatePerPeriod.getTenor();

                log.info("outstandingPrincipal: {}", loanPrincipal);
                log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getRate());
                log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenor());
                log.info("totalInterestOnLoan: {}", totalInterestOnLoan);
                
                periodicRepaymentAmount = (loanPrincipal + totalInterestOnLoan) / repaymentDateDto.getRemainTenure();
                Double outstandingPrincipal = loanPrincipal;
                Double installmentPrincipal = loanPrincipal/loanDetails.getTenorValue();
                Double installmentInterest = totalInterestOnLoan/loanDetails.getTenorValue();




                log.info("periodicRepaymentAmount: {}", periodicRepaymentAmount);

                for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {
                    LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                    LocalDate repaymentDate = LocalDate.parse(repaymentDateDto.getStarDate());

                    switch(loanDetails.getRepaymentFrequency().toString()){
                        case "DAILY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusDays(i)).toLocalDate().atStartOfDay());
                            break;
                        case "WEEKLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusWeeks(i)).toLocalDate().atStartOfDay());
                            break;
                        case "MONTHLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusMonths(i)).toLocalDate().atStartOfDay());
                            break;
                        case "QUARTERLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusMonths(i * 3L)).toLocalDate().atStartOfDay());
                            break;
                        case "BI_ANNUALLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusMonths(i * 6L)).toLocalDate().atStartOfDay());
                            break;
                        case "ANNUALLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusYears(i)).toLocalDate().atStartOfDay());
                            break;
                    }

                    nextLoanSchedule.setTotalAmount(Double.parseDouble(decimalFormat.format(periodicRepaymentAmount)));
                    nextLoanSchedule.setPrincipal(Double.parseDouble(decimalFormat.format(installmentPrincipal)));
                    nextLoanSchedule.setInterest(Double.parseDouble(decimalFormat.format(installmentInterest)));
                    nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                    nextLoanSchedule.setCreatedBy(request.getPermission().getUser().getUsername());
                    nextLoanSchedule.setCreatedById(request.getPermission().getUser().getId());
                    nextLoanSchedule.setDateCreated(LocalDateTime.now());
                    nextLoanSchedule.setLastModifiedBy(request.getPermission().getUser().getUsername());
                    nextLoanSchedule.setLastModifiedById(request.getPermission().getUser().getId());
                    nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                    nextLoanSchedule.setLoanId(loanId);
                    nextLoanSchedule.setCurrency(loanOptional.get().getCurrency());
                    nextLoanSchedule.setTenantId("tenant-id");

                    
                    //set opening principal balance before repayment.
                    nextLoanSchedule.setOpeningPrincialBalance(Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                    outstandingPrincipal = outstandingPrincipal - installmentPrincipal;
                        
                    //set balance principal after repayment.
                    nextLoanSchedule.setOutstandingPrincialBalance(Double.parseDouble(decimalFormat.format(outstandingPrincipal)));

                    finalLoanSchedule[i] = nextLoanSchedule;
                }

            } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {

                totalInterestOnLoan = effectiveInterestRatePerPeriod.getRate() * loanPrincipal * effectiveInterestRatePerPeriod.getTenor();

                log.info("outstandingPrincipal: {}", loanPrincipal);
                log.info("effectiveInterestRatePerPeriod: {}", effectiveInterestRatePerPeriod.getRate());
                log.info("effectiveTenure: {}", effectiveInterestRatePerPeriod.getTenor());
                log.info("totalInterestOnLoan: {}", totalInterestOnLoan);
                
                Double princpalPerSchedule = 0.0; // no principal is paid until the end of the loan tenor for bullet repayment
                Double outstandingPrincipal = loanPrincipal;
                periodicRepaymentAmount = totalInterestOnLoan / repaymentDateDto.getRemainTenure();

                for (int i = 0; i < repaymentDateDto.getRemainTenure(); i++) {
                    LoanRepaymentScheduleDto nextLoanSchedule = new LoanRepaymentScheduleDto();
                    LocalDate repaymentDate = LocalDate.parse(repaymentDateDto.getStarDate());

                    if(i == repaymentDateDto.getRemainTenure()- 1){
                        periodicRepaymentAmount = periodicRepaymentAmount + loanPrincipal;
                        princpalPerSchedule = loanPrincipal;
                        outstandingPrincipal = 0.0;
                    }

                    nextLoanSchedule.setOpeningPrincialBalance(Double.parseDouble(decimalFormat.format(princpalPerSchedule)));
                    nextLoanSchedule.setOutstandingPrincialBalance(Double.parseDouble(decimalFormat.format(outstandingPrincipal)));



                    switch(loanDetails.getRepaymentFrequency().toString()){
                        case "DAILY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusDays(i)).toLocalDate().atStartOfDay());
                            break;
                        case "WEEKLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusWeeks(i)).toLocalDate().atStartOfDay());
                            break;
                        case "MONTHLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusMonths(i)).toLocalDate().atStartOfDay());
                            break;
                        case "QUARTERLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusMonths(i * 3L)).toLocalDate().atStartOfDay());
                            break;
                        case "BI_ANNUALLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusMonths(i * 6L)).toLocalDate().atStartOfDay());
                            break;
                        case "ANNUALLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(repaymentDate.plusYears(i)).toLocalDate().atStartOfDay());
                            break;
                    }

                    nextLoanSchedule.setTotalAmount(Double.parseDouble(decimalFormat.format(periodicRepaymentAmount)));
                    nextLoanSchedule.setPrincipal(Double.parseDouble(decimalFormat.format(princpalPerSchedule)));
                    nextLoanSchedule.setInterest(Double.parseDouble(decimalFormat.format(totalInterestOnLoan/loanDetails.getTenorValue())));
                    nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                    nextLoanSchedule.setCreatedBy(request.getPermission().getUser().getUsername());
                    nextLoanSchedule.setCreatedById(request.getPermission().getUser().getId());
                    nextLoanSchedule.setDateCreated(LocalDateTime.now());
                    nextLoanSchedule.setLastModifiedBy(request.getPermission().getUser().getUsername());
                    nextLoanSchedule.setLastModifiedById(request.getPermission().getUser().getId());
                    nextLoanSchedule.setLastModifiedDate(LocalDateTime.now());
                    nextLoanSchedule.setLoanId(loanId);
                    nextLoanSchedule.setCurrency(loanOptional.get().getCurrency());
                    nextLoanSchedule.setTenantId("tenant-id");



                    finalLoanSchedule[i] = nextLoanSchedule;
                }
        } else {
                throw new BadRequestException("Invalid loan repayment pattern");
            }

            updateLoanRepaymentSchedule(loanId, finalLoanSchedule);
            return finalLoanSchedule;

        } else {
            throw new BadRequestException("Loan with loan ID " + loanId + " not found");
        }
    }

    private RepaymentDateDto calculateFirstRepaymentDate(LoanModel loanDetails) {
        String starDate = null;
        int remainTenure = loanDetails.getTenorValue();
        int moratoriumTenor = loanDetails.getMoratoriumValue();

        if (Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())) {
            
            // check if moratorium is included or not include
            if(loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.INCLUDED_IN_LOAN)){
                if (loanDetails.getMoratoriumValue() > 0) {
                    if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.DAYS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor ; 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor / 7;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4 * 3);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4 * 6);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4 * 12);
                        }

                        starDate = Date.valueOf(LocalDate.now().plusDays(moratoriumTenor)).toString();

                    } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.WEEKS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor * 7; 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4 * 3);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4 * 6);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)){
                            moratoriumTenor = moratoriumTenor / (7 * 4 * 12);
                        }

                        starDate = Date.valueOf(LocalDate.now().plusWeeks(moratoriumTenor)).toString();

                    } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.MONTHS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor * (7 * 4); 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor * 4;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor ;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor / 3;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                            moratoriumTenor = moratoriumTenor / 6;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)){
                            moratoriumTenor = moratoriumTenor / 12;
                        }

                        starDate = Date.valueOf(LocalDate.now().plusMonths(moratoriumTenor)).toString();

                    } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.YEARS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor * (7 * 4 * 12); 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor * (4 * 12);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor * 12 ;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor * 4;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                            moratoriumTenor = moratoriumTenor * 2;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)){
                            moratoriumTenor = moratoriumTenor;
                        }

                        starDate = Date.valueOf(LocalDate.now().plusYears(loanDetails.getMoratoriumValue())).toString();
                    }
                    starDate = Date.valueOf(LocalDate.now().plusMonths(loanDetails.getMoratoriumValue())).toString();
                } else {
                    throw new BadRequestException("Moratorium period cannot be less than 1");
                }

            } else if(loanDetails.getMoratoriumDuration().equals(MoratoriumDuration.NOT_INCLUDED_IN_LOAN)){

                    if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.DAYS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor ; 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 7);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 7 * 4);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 7 * 4 * 3);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 7 * 4 * 6); 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 7 * 4 * 12); 
                        }

                    } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.WEEKS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() * 7); 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor;
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / (7 * 4));
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / (7 * 4 * 3));
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / (7 * 4 * 6));
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY))   {
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / (7 * 4 * 12));
                        }       

                    } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.MONTHS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() * (7 * 4)); 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() * 4);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue());
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 3);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 6);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.ANNUALLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() / 12);
                        }

                    } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.YEARS)){
                        if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.DAILY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() * (7 * 4 * 12)); 
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.WEEKLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() * (4 * 12));
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.MONTHLY)){
                            moratoriumTenor = moratoriumTenor - Math.round(loanDetails.getMoratoriumValue() * 12);
                        } else if(loanDetails.getRepaymentFrequencyPeriod().equals(LoanRepaymentFrequency.QUARTERLY)){
                            moratoriumTenor = moratoriumTenor ;
                    }

                starDate = Date.valueOf(LocalDate.now()).toString();
            }
    
            }
        
        }
        
        RepaymentDateDto repaymentDateDto = new RepaymentDateDto();
        repaymentDateDto.setStarDate(starDate);
        repaymentDateDto.setRemainTenure(remainTenure);
        return repaymentDateDto;
        
    }  

    public static EffectiveLoanDetailsDto getEffectiveLoanDetails(LoanModel loanDetails) {
        double rate = 0.0; 
        double tenor = 0.0;

        if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.DAILY)){ 
            rate = (double) loanDetails.getInterestRate() / (100 * 365); 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.DAILY, loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.WEEKLY)){
            rate = (double) loanDetails.getInterestRate() / (100 * 52); 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.WEEKLY, loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.MONTHLY)){
            rate = (double) loanDetails.getInterestRate() / (100 * 12); 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.MONTHLY, loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.QUARTERLY)){
            rate = (double) loanDetails.getInterestRate() / (100 * 4); 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.QUARTERLY, loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
            rate = (double) loanDetails.getInterestRate() / (100 * 2); 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.BI_ANNUALLY, loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.ANNUALLY)){
            rate = (double) loanDetails.getInterestRate() / 100; 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.ANNUALLY, loanDetails.getTenorPeriod().toString(), loanDetails.getTenorValue());
        }
        
        EffectiveLoanDetailsDto effectiveLoanDetails = new EffectiveLoanDetailsDto();
        effectiveLoanDetails.setRate(rate);
        effectiveLoanDetails.setTenor(tenor);
        return effectiveLoanDetails;
    }

    private static double getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency loanRepaymentFrequency, String loanTenorPeriod, double tenorValue) {
        // Calculate effective interest rate
        log.info("loanRepaymentFrequency: {}", loanRepaymentFrequency);
        log.info("loanTenorPeriod: {}", loanTenorPeriod);
        log.info("tenorValue: {}", tenorValue);

        double tenor = 0.0;
        if(loanTenorPeriod.equals("HOURS")){ 
            log.info("here hours");
            if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)){
                tenor = tenorValue / 24 ; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)){
                tenor = tenorValue / (24 * 7); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)){
                tenor = tenorValue / (24 * 30); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)){
                tenor = tenorValue / (24 * 30 * 3); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                tenor = tenorValue / (24 * 30 * 6); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)){
                tenor = tenorValue / (24 * 30 * 12); 
            }
        } else if(loanTenorPeriod.equals("DAYS")){
            log.info("here days");
            if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)){
                tenor = tenorValue; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)){
                tenor = tenorValue / (7); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)){
                tenor = tenorValue / (7 * 4); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)){
                tenor = tenorValue / (7 * 4 * 3); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                tenor = tenorValue / (7 * 4 * 6); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)){
                tenor = tenorValue / (7 * 4 * 12); 
            }
           
        } else if(loanTenorPeriod.equals("WEEKS")){
            log.info("here weeks");
            if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)){
                tenor = tenorValue * 7; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)){
                tenor = tenorValue; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)){
                tenor = tenorValue / 4; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)){
                tenor = tenorValue / (4 * 3); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                tenor = tenorValue / (4 * 6); 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)){
                tenor = tenorValue / (4 * 12); 
            }

        } else if(loanTenorPeriod.equals("MONTHS")){
            log.info("here months");
            if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)){
                tenor = tenorValue * 30; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)){
                tenor = tenorValue * 4;
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)){
                tenor = tenorValue; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)){
                tenor = tenorValue / 3; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                tenor = tenorValue / 6; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)){
                tenor = tenorValue / 12; 
            }
            
        } else if(loanTenorPeriod.equals("YEARS")){
            log.info("here days");
            if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.DAILY)){
                tenor = tenorValue * 365; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.WEEKLY)){
                tenor = tenorValue * 52; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.MONTHLY)){
                tenor = tenorValue * 12; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.QUARTERLY)){
                tenor = tenorValue * 4; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.BI_ANNUALLY)){
                tenor = tenorValue * 2; 
            } else if(loanRepaymentFrequency.equals(LoanRepaymentFrequency.ANNUALLY)){
                tenor = tenorValue; 
            }
        }

        return tenor;
    }


    private void updateLoanRepaymentSchedule(UUID loanId, LoanRepaymentScheduleDto[] loanRepaymentSchedule) {

        List<LoanRepaymentScheduleModel> loanSchedule = this.loanRepaymentScheduleRepository.findByLoanId(loanId);

        //empty old loan schedule   
        if(loanSchedule.size() > 0){
            for (LoanRepaymentScheduleModel loanRepaymentScheduleModel : loanSchedule) {
                this.loanRepaymentScheduleRepository.delete(loanRepaymentScheduleModel);
            }
        }

        for (LoanRepaymentScheduleDto LoanRepaymentScheduleDto : loanRepaymentSchedule) {

            LoanRepaymentScheduleModel loanRepaymentScheduleModel = new LoanRepaymentScheduleModel();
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

    public List<LoanRepaymentScheduleDto> getLoanRepaymentScheduleList(UUID loanId, RequestBodyWrapperDto populateUserDetails, HttpServletRequest httpServletRequest) {
        LoanModel loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan for loanId: " + loanId + " not found"));

        List<LoanRepaymentScheduleModel> rawLoanSchedule = loanRepaymentScheduleRepository.findByLoanId(loanId);
        List<LoanRepaymentScheduleDto> loanRepaymentScheduleDtoList =  new ArrayList<LoanRepaymentScheduleDto>();
        Double openingPrincialBalance = loan.getPrincipal().doubleValue();

        for (LoanRepaymentScheduleModel loanRepaymentScheduleModel : rawLoanSchedule) {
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

            loanRepaymentScheduleDto.setOpeningPrincialBalance(openingPrincialBalance);
            openingPrincialBalance = openingPrincialBalance - loanRepaymentScheduleModel.getPrincipal() - loanRepaymentScheduleModel.getPenaltyPaid();
            loanRepaymentScheduleDto.setOutstandingPrincialBalance(openingPrincialBalance);

            loanRepaymentScheduleDtoList.add(loanRepaymentScheduleDto);
        }

        return loanRepaymentScheduleDtoList;
    }

}

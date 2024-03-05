package com.bazaratech.seabaas.services;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cglib.core.Local;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.dto.EffectiveLoanDetailsDto;
import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.enums.LoanRepaymentFrequency;
import com.bazaratech.seabaas.enums.LoanRepaymentPattern;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.model.ProductModel;
import com.bazaratech.seabaas.repository.ProductRepository;

@Service
public class LoanRepaymentScheduleService {
   private final Logger log = LoggerFactory.getLogger(this.getClass());
   private final ModelMapper modelMapper;
   private ProductRepository productRepository;

    public LoanRepaymentScheduleService(ProductRepository productRepository ,ModelMapper modelMapper) {
         this.modelMapper = modelMapper;
         this.productRepository = productRepository;
    }

    public LoanRepaymentScheduleModel[] generateLoanRepaymentSchedule(LoanDto loanDetails, UUID productId) {

        Optional<ProductModel> productOptional = Optional.ofNullable(productRepository.findById(productId))
                .orElseThrow(() -> new BadRequestException("Product not found"));

        if (productOptional.isPresent()) {
            ProductModel product = productOptional.get();
            log.info("Creating loan repayment schedule for product with ID {}", productId);
            
            // calculate interest on the loan
            double totalInterestOnLoan = 0.0;
            double periodicRepaymentAmount = 0.0;
            double loanPrincipal = 0.0;
            Date firstRepaymentDate = calculateFirstRepaymentDate(loanDetails);
            LoanRepaymentScheduleModel[] finalLoanSchedule = null;

            if (loanDetails.getEquityContribution() != null) {
                loanPrincipal = loanDetails.getPrincipal().doubleValue() - ( loanDetails.getPrincipal().doubleValue() * (loanDetails.getEquityContribution().doubleValue() / 100));
            } else {
                loanPrincipal = loanDetails.getPrincipal().doubleValue();
            }

            EffectiveLoanDetailsDto effectiveInterestRatePerPeriod = getEffectiveLoanDetails(loanDetails);

            if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.REDUCING_BALANCE)) {

                double installmentInterest = 0.0;
                double installmentPrincipal = 0.0;
                double outstandingPrincipal = loanPrincipal;
                    


                    for (int i = 1; i < loanDetails.getTenorValue(); i++) {

                        periodicRepaymentAmount = outstandingPrincipal * (effectiveInterestRatePerPeriod.getRate() * Math.pow((1 + effectiveInterestRatePerPeriod.getRate()), effectiveInterestRatePerPeriod.getTenor())) / (Math.pow((1 + effectiveInterestRatePerPeriod.getRate()), effectiveInterestRatePerPeriod.getTenor()) - 1);
                        installmentInterest = outstandingPrincipal * effectiveInterestRatePerPeriod.getRate();
                        installmentPrincipal = periodicRepaymentAmount - installmentInterest;
                        outstandingPrincipal = outstandingPrincipal - installmentPrincipal;

                        LoanRepaymentScheduleModel nextLoanSchedule = new LoanRepaymentScheduleModel();
                        nextLoanSchedule.setId(loanDetails.getId());

                        switch(loanDetails.getRepaymentFrequency()){
                            case "DAILY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusDays(i)).toString());
                                break;
                            case "WEEKLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusWeeks(i)).toString());
                                break;
                            case "MONTHLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i)).toString());
                                break;
                            case "QUARTERLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i * 3)).toString());
                                break;
                            case "BI_ANNUALLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i * 6)).toString());
                                break;
                            case "ANNUALLY":
                                nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusYears(i)).toString());
                                break;
                        }

                        nextLoanSchedule.setTotalAmount(periodicRepaymentAmount);
                        nextLoanSchedule.setPrincipal(installmentPrincipal);
                        nextLoanSchedule.setInterest(installmentInterest);
                        nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                        finalLoanSchedule[i] = nextLoanSchedule;
                        
                    }


            } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.FIXED)) {
                totalInterestOnLoan = effectiveInterestRatePerPeriod.getRate() * loanPrincipal * effectiveInterestRatePerPeriod.getTenor();
                
                periodicRepaymentAmount = (loanPrincipal + totalInterestOnLoan) / loanDetails.getTenorValue();

                for (int i = 1; i < loanDetails.getTenorValue(); i++) {
                    LoanRepaymentScheduleModel nextLoanSchedule = new LoanRepaymentScheduleModel();
                    nextLoanSchedule.setId(loanDetails.getId());

                    switch(loanDetails.getRepaymentFrequency()){
                        case "DAILY":
                            nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusDays(i)).toString());
                            break;
                        case "WEEKLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusWeeks(i)).toString());
                            break;
                        case "MONTHLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i)).toString());
                            break;
                        case "QUARTERLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i * 3)).toString());
                            break;
                        case "BI_ANNUALLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusMonths(i * 6)).toString());
                            break;
                        case "ANNUALLY":
                            nextLoanSchedule.setDueDate(Date.valueOf(LocalDate.now().plusYears(i)).toString());
                            break;
                    }

                    nextLoanSchedule.setTotalAmount(periodicRepaymentAmount);
                    nextLoanSchedule.setPrincipal(loanPrincipal/loanDetails.getTenorValue());
                    nextLoanSchedule.setInterest(totalInterestOnLoan/loanDetails.getTenorValue());
                    nextLoanSchedule.setPaymentStatus(LoanRepaymentStatus.NOT_DUE);
                    finalLoanSchedule[i] = nextLoanSchedule;
                }

            } else if (loanDetails.getRepaymentPattern().equals(LoanRepaymentPattern.BULLET)) {
                //todo : Bullet calculation
            } else {
                throw new BadRequestException("Invalid loan repayment pattern");
            }
            


            return finalLoanSchedule;
        } else {
            throw new BadRequestException("Product with ID " + productId + " not found");
        }
    }

    private Date calculateFirstRepaymentDate(LoanDto loanDetails) {
        Date starDate = null;

        if (Boolean.TRUE.equals(loanDetails.getIsMoratoriumReq())) {
            if (Integer.parseInt(loanDetails.getMoratoriumPeriod()) > 0) {
                if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.DAYS)){
                    starDate = Date.valueOf(LocalDate.now().plusDays(Integer.parseInt(loanDetails.getMoratoriumPeriod())));
                } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.WEEKS)){
                    starDate = Date.valueOf(LocalDate.now().plusWeeks(Integer.parseInt(loanDetails.getMoratoriumPeriod())));
                } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.MONTHS)){
                    starDate = Date.valueOf(LocalDate.now().plusMonths(Integer.parseInt(loanDetails.getMoratoriumPeriod())));
                } else if(loanDetails.getMoratoriumPeriod().equals(LoanTenorPeriod.YEARS)){
                    starDate = Date.valueOf(LocalDate.now().plusYears(Integer.parseInt(loanDetails.getMoratoriumPeriod())));
                }
                starDate = Date.valueOf(LocalDate.now().plusMonths(Integer.parseInt(loanDetails.getMoratoriumPeriod())));
            } else {
                throw new BadRequestException("Moratorium period cannot be less than 1");
            }
        } else {
            return new Date(System.currentTimeMillis());
        }


        return starDate;
    }  

    private EffectiveLoanDetailsDto getEffectiveLoanDetails(LoanDto loanDetails) {
        double rate = 0.0; 
        double tenor = 0.0;

        if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.DAILY)){ 
            rate = (double) loanDetails.getInterestRate() / 365; 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.DAILY, loanDetails.getTenorPeriod(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.WEEKLY)){
            rate = (double) loanDetails.getInterestRate() / 52; 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.WEEKLY, loanDetails.getTenorPeriod(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.MONTHLY)){
            rate = (double) loanDetails.getInterestRate() / 12; 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.MONTHLY, loanDetails.getTenorPeriod(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.QUARTERLY)){
            rate = (double) loanDetails.getInterestRate() / 4; 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.QUARTERLY, loanDetails.getTenorPeriod(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.BI_ANNUALLY)){
            rate = (double) loanDetails.getInterestRate() / 2; 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.BI_ANNUALLY, loanDetails.getTenorPeriod(), loanDetails.getTenorValue());
        } else if(loanDetails.getRepaymentFrequency().equals(LoanRepaymentFrequency.ANNUALLY)){
            rate = (double) loanDetails.getInterestRate(); 
            tenor = getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency.ANNUALLY, loanDetails.getTenorPeriod(), loanDetails.getTenorValue());
        }
        
        EffectiveLoanDetailsDto effectiveLoanDetails = new EffectiveLoanDetailsDto();
        effectiveLoanDetails.setRate(rate);
        effectiveLoanDetails.setTenor(tenor);
        return effectiveLoanDetails;
    }

    private double getEffectiveLoanTenorPerRepaymentFrequency(LoanRepaymentFrequency loanRepaymentFrequency, String loanTenorPeriod, double tenorValue) {
        // Calculate effective interest rate
        double tenor = 0.0;
        if(loanTenorPeriod.equals(LoanTenorPeriod.HOURS)){ 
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
        } else if(loanTenorPeriod.equals(LoanTenorPeriod.DAYS)){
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
           
        } else if(loanTenorPeriod.equals(LoanTenorPeriod.WEEKS)){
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

        } else if(loanTenorPeriod.equals(LoanTenorPeriod.MONTHS)){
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
            
        } else if(loanTenorPeriod.equals(LoanTenorPeriod.YEARS)){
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



}

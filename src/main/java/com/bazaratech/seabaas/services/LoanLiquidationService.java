package com.bazaratech.seabaas.services;

import org.hibernate.validator.constraints.UUID;
import org.springframework.beans.factory.annotation.Autowired;

import com.bazaratech.seabaas.dto.request.LoanLiquidationDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.services.LoanRepaymentScheduleService;

public class LoanLiquidationService {
    private final LoanRepository loanRepository;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;


    @Autowired
    public LoanLiquidationService(LoanRepository loanRepository, LoanRepaymentScheduleService loanRepaymentScheduleService) {
        this.loanRepository = loanRepository;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
    }   
    

    public String liquidateLoan(LoanLiquidationDto loanLiquidationDto) {

        return "Loan Liquidation Successful";
    }
}

package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.CustomerObligorLimitDto;
import com.bazaratech.seabaas.model.lms.CustomerObligorLimitModel;
import com.bazaratech.seabaas.repository.lms.CustomerObligorLimitRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.OverdraftContractRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import org.springframework.security.access.annotation.Secured;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Service class responsible for managing and processing customer obligor limits.
 * <p>
 * This service contains the business logic related to setting, updating, and retrieving
 * the obligor limits associated with customers.
 * </p>
 **/
 @Service
public class CustomerObligorLimitService {

    private final CustomerObligorLimitRepository customerObligorLimitRepository;

    private final LoanRepository loanRepository;

    private final OverdraftContractRepository overdraftContractRepository;

    private final CommonUtil commonUtil;

    public CustomerObligorLimitService(CustomerObligorLimitRepository customerObligorLimitRepository, LoanRepository loanRepository, OverdraftContractRepository overdraftContractRepository, CommonUtil commonUtil) {
        this.customerObligorLimitRepository = customerObligorLimitRepository;
        this.loanRepository = loanRepository;
        this.overdraftContractRepository = overdraftContractRepository;
        this.commonUtil = commonUtil;
    }


    public CustomerObligorLimitDto updateCustomerObligorLimit(CustomerObligorLimitDto customerObligorLimitDto) {

        Optional<CustomerObligorLimitModel> customerObligorLimitModelOptional  = customerObligorLimitRepository.findByCustomerId(customerObligorLimitDto.getCustomerId());

        CustomerObligorLimitModel customerObligorLimitModel;

        if(customerObligorLimitModelOptional.isPresent()) {

            customerObligorLimitModel = customerObligorLimitModelOptional.get();
            customerObligorLimitModel.setObligorLimit(customerObligorLimitDto.getObligorLimit());
            customerObligorLimitModel.setJustification(customerObligorLimitDto.getJustification());

        } else {
            customerObligorLimitModel = CustomerObligorLimitModel.builder()
                    .customerId(customerObligorLimitDto.getCustomerId())
                    .customerCategoryId(customerObligorLimitDto.getCustomerCategory())
                    .obligorLimit(customerObligorLimitDto.getObligorLimit())
                    .justification(customerObligorLimitDto.getJustification())
                    .build();
        }

        customerObligorLimitModel =  customerObligorLimitRepository.save(customerObligorLimitModel);

        return CustomerObligorLimitDto.builder()
                .customerId(customerObligorLimitModel.getCustomerId())
                .customerCategory(customerObligorLimitDto.getCustomerCategory())
                .obligorLimit(customerObligorLimitModel.getObligorLimit())
                .justification(customerObligorLimitDto.getJustification())
                .build();
    }

    public CustomerObligorLimitDto getCustomerObligorLimit(String customerId) {

        Optional<CustomerObligorLimitModel> customerObligorLimitModelOptional  = customerObligorLimitRepository.findByCustomerId(customerId);

        BigDecimal totalLoanObiligation = commonUtil.calculateTotalCustomerLoanObligation(customerId,  loanRepository, overdraftContractRepository);

        return customerObligorLimitModelOptional.map(customerObligorLimitModel -> CustomerObligorLimitDto.builder()
                .customerId(customerObligorLimitModel.getCustomerId())
                .customerCategory(customerObligorLimitModel.getCustomerCategoryId())
                .obligorLimit(CommonUtil.roundBigDecimalAmount(customerObligorLimitModel.getObligorLimit()))
                .justification(customerObligorLimitModel.getJustification())
                .totalCreditAmount(totalLoanObiligation)
                .build()).orElse(null);
    }
}

package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.CustomerObligorLimitDto;
import com.bazaratech.seabaas.model.AccuralRecordModel;
import com.bazaratech.seabaas.model.CustomerObligorLimitModel;
import com.bazaratech.seabaas.repository.AccuralRecordRepository;
import com.bazaratech.seabaas.repository.CustomerObligorLimitRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class CustomerObligorLimitService {

    private final CustomerObligorLimitRepository customerObligorLimitRepository;

    public CustomerObligorLimitService(CustomerObligorLimitRepository customerObligorLimitRepository) {
        this.customerObligorLimitRepository = customerObligorLimitRepository;
    }

    public CustomerObligorLimitDto updateCustomerObligorLimit(CustomerObligorLimitDto customerObligorLimitDto) {

        Optional<CustomerObligorLimitModel> customerObligorLimitModelOptional  = customerObligorLimitRepository.findByCustomerId(customerObligorLimitDto.getCustomerId());

        CustomerObligorLimitModel customerObligorLimitModel;

        if(customerObligorLimitModelOptional.isPresent()) {

            customerObligorLimitModel = customerObligorLimitModelOptional.get();
            customerObligorLimitModel.setObligorLimit(customerObligorLimitDto.getObligorLimit());

        } else {
            customerObligorLimitModel = CustomerObligorLimitModel.builder()
                    .customerId(customerObligorLimitDto.getCustomerId())
                    .customerCategoryId(customerObligorLimitDto.getCustomerCategory())
                    .obligorLimit(customerObligorLimitDto.getObligorLimit())
                    .build();
        }

        customerObligorLimitModel =  customerObligorLimitRepository.save(customerObligorLimitModel);

        return CustomerObligorLimitDto.builder()
                .customerId(customerObligorLimitModel.getCustomerId())
                .customerCategory(customerObligorLimitDto.getCustomerCategory())
                .obligorLimit(customerObligorLimitModel.getObligorLimit())
                .build();
    }

    public CustomerObligorLimitDto getCustomerObligorLimit(String customerId) {

        Optional<CustomerObligorLimitModel> customerObligorLimitModelOptional  = customerObligorLimitRepository.findByCustomerId(customerId);

        return customerObligorLimitModelOptional.map(customerObligorLimitModel -> CustomerObligorLimitDto.builder()
                .customerId(customerObligorLimitModel.getCustomerId())
                .customerCategory(customerObligorLimitModel.getCustomerCategoryId())
                .obligorLimit(customerObligorLimitModel.getObligorLimit())
                .build()).orElse(null);
    }
}

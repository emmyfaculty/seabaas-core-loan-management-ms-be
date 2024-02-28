package com.bazaratech.seabaas.services;

import java.util.Optional;
import java.util.UUID;

import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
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

    public LoanRepaymentScheduleModel[] generateLoanRepaymentSchedule(LoanDto loanDto, UUID productId) {

        Optional<ProductModel> productOptional = Optional.ofNullable(productRepository.findById(productId))
                .orElseThrow(() -> new NotFoundException("Product not found"));

        if (productOptional.isPresent()) {
            ProductModel product = productOptional.get();
            log.info("Creating loan repayment schedule for product with ID {}", productId);

            // Create loan repayment schedule
            return null;
        } else {
            throw new NotFoundException("Product with ID " + productId + " not found");
        }
    }


}

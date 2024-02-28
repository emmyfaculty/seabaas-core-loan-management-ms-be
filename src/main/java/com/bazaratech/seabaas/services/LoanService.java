package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.ProductModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import org.modelmapper.ModelMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LoanService {
    private final LoanRepository loanRepository;
    private final Logger log = LoggerFactory.getLogger(this.getClass());
    private final ModelMapper modelMapper;

    @Autowired
    public LoanService(LoanRepository loanRepository, ModelMapper modelMapper) {
        this.loanRepository = loanRepository;
        this.modelMapper = modelMapper;
    }

    public LoanDto createLoan(LoanDto newLoan){
        LoanModel loanModel = modelMapper.map(newLoan,LoanModel.class);
        loanModel.setCreatedById(UUID.randomUUID());
        loanModel.setCreatedBy("TEST");
        loanModel.setDateCreated(getCurrentTimestamp());
        LoanModel res = loanRepository.save(loanModel);
        return modelMapper.map(res, LoanDto.class);
    }

public LoanModel updateLoan(String loanId, LoanModel updatedLoan) {
    Optional<LoanModel> existingLoanOptional = Optional.ofNullable(loanRepository.findById(convertStringToUuid(loanId))
            .orElseThrow(() -> new NotFoundException("Loan not found")));

    if (existingLoanOptional.isPresent()) {
        LoanModel existingLoan = existingLoanOptional.get();

        // Copy non-null properties from updatedLoan to existingLoan
        BeanUtils.copyProperties(updatedLoan, existingLoan, getNullPropertyNames(updatedLoan));

        // Save the updated loan
        return loanRepository.save(existingLoan);
    } else {
        // Handle case where the loan with given ID doesn't exist
        throw new NotFoundException("Loan with ID " + loanId + " not found");
    }
}

    // Helper method to get null property names
    private String[] getNullPropertyNames(Object source) {
        final BeanWrapper src = new BeanWrapperImpl(source);
        java.beans.PropertyDescriptor[] pds = src.getPropertyDescriptors();

        Set<String> emptyNames = new HashSet<>();
        for (java.beans.PropertyDescriptor pd : pds) {
            Object srcValue = src.getPropertyValue(pd.getName());
            if (srcValue == null) emptyNames.add(pd.getName());
        }

        String[] result = new String[emptyNames.size()];
        return emptyNames.toArray(result);
    }
    public void deleteLoan(UUID loanId) {
        LoanModel existingLoan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan not found"));

        loanRepository.delete(existingLoan);
    }
    public List<LoanDto> filterLoans(UUID loanId, ProductDto product) {
        if (loanId != null) {
            return loanRepository.findById(loanId).map(this::convertModelToDto)
                    .stream().collect(Collectors.toList());
        } else if (product != null) {
            ProductModel productModel = modelMapper.map(product, ProductModel.class);

            return loanRepository.findByProductId(productModel).stream().map(this::convertModelToDto).collect(Collectors.toList());
        } else {
            return loanRepository.findAll().stream().map(this::convertModelToDto).collect(Collectors.toList());
        }
    }

    public Page<LoanDto> getAllLoans(Pageable pageable){
        return loanRepository.findAll(pageable).map(this::convertModelToDto);
    }

    public LoanDto convertModelToDto(LoanModel loanModel) {
        return modelMapper.map(loanModel, LoanDto.class);
    }

    private LocalDateTime getCurrentTimestamp(){
        return LocalDateTime.now();
    }
    private UUID convertStringToUuid(String stringValue){
        UUID uuidValue = null;
        try {
            uuidValue = UUID.fromString(stringValue);
            log.info("UUID value: " + uuidValue);
        } catch (IllegalArgumentException e) {
            log.error("Invalid UUID string: {}", e.getLocalizedMessage());
        }
        return uuidValue;
    }
}

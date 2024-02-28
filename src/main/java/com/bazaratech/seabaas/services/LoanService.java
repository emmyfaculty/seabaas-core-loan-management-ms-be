package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.mapper.LoanMapper;
import com.bazaratech.seabaas.mapper.ProductMapper;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.ProductModel;
import com.bazaratech.seabaas.repository.LoanRepository;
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

@Service
public class LoanService {
 private final LoanRepository loanRepository;

    private final Logger log = LoggerFactory.getLogger(this.getClass());

    private final LoanMapper loanMapper = LoanMapper.INSTANCE;
    private final ProductMapper productMapper = ProductMapper.INSTANCE;

    @Autowired
    public LoanService(LoanRepository loanRepository) {
        this.loanRepository = loanRepository;
    }
    public LoanDto createLoan(LoanModel newLoan){
        //LoanModel loan = loanMapper.loanDtoToLoan(newLoan);

        // to be updated with actual creator details
        //loan.setCreatedBy("");
        //loan.setCreatedById(null);

        LoanModel savedLoan = loanRepository.save(newLoan);
        return loanMapper.loanToLoanDto(savedLoan);
    }
/*
    public LoanDto updateLoan(UUID loanId, LoanDto updatedLoanDto) {
        LoanModel existingLoan = loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan not found"));

        loanMapper.updateLoanFromDto(updatedLoanDto, existingLoan);

        // to be updated with actual updater details
        existingLoan.setLastModifiedBy("");
        existingLoan.setLastModifiedById(null);
        existingLoan.setLastModifiedDate(getCurrentTimestamp());

        LoanModel updatedLoan = loanRepository.save(existingLoan);
        return loanMapper.loanToLoanDto(updatedLoan);
    }
*/
public LoanModel updateLoan(String loanId, LoanModel updatedLoan) {
    Optional<LoanModel> existingLoanOptional = loanRepository.findById(convertStringToUuid(loanId));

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
            return loanMapper.loanListToLoanDtoList(loanRepository.findById(loanId).stream().toList());
        } else if (product != null) {
            ProductModel productModel =productMapper.productDtoToProduct(product);

            return loanMapper.loanListToLoanDtoList(loanRepository.findByProductId(productModel));
        } else {
            return loanMapper.loanListToLoanDtoList(loanRepository.findAll());
        }
    }

    public Page<LoanModel> getAllLoans(Pageable pageable){
        return loanRepository.findAll(pageable);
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

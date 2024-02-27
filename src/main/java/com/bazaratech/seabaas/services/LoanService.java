package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.ProductDto;
import com.bazaratech.seabaas.exceptions.NotFoundException;
import com.bazaratech.seabaas.mapper.LoanMapper;
import com.bazaratech.seabaas.mapper.ProductMapper;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.ProductModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class LoanService {
    @Autowired
    LoanRepository loanRepository;

    LoanMapper loanMapper;
    ProductMapper productMapper;

    /*@Autowired
    public LoanService(LoanRepository loanRepository, LoanMapper loanMapper, ProductMapper productMapper) {
        this.loanRepository = loanRepository;
        this.loanMapper = loanMapper;
        this.productMapper = productMapper;
    }
     */
    public LoanDto createLoan(LoanDto loanDto){
        LoanModel loan = loanMapper.loanDtoToLoan(loanDto);

        // to be updated with actual creator details
        loan.setCreatedBy("");
        loan.setCreatedById(null);

        LoanModel savedLoan = loanRepository.save(loan);
        return loanMapper.loanToLoanDto(savedLoan);
    }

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
}

package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.repository.LoanRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class LoanService {
    private final LoanRepository loanRepository;

    public LoanService(LoanRepository loanRepository) {
        this.loanRepository = loanRepository;
    }
    public LoanModel createLoan(LoanModel application){
        return loanRepository.save(application);
    }
    public Page<LoanModel> getAllLoans(Pageable pageable){
        return loanRepository.findAll(pageable);
    }
}

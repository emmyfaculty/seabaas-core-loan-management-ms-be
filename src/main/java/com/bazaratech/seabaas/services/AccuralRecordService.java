package com.bazaratech.seabaas.services;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.bazaratech.seabaas.repository.AccuralRecordRepository;
import com.bazaratech.seabaas.model.AccuralRecordModel;

@Service
public class AccuralRecordService {

    private final AccuralRecordRepository accuralRecordRepository;

    public AccuralRecordService(AccuralRecordRepository accuralRecordRepository) {
        this.accuralRecordRepository = accuralRecordRepository;
    }

    public List<AccuralRecordModel> getAccuralsPerLoan(UUID loanId) {
        return accuralRecordRepository.findByLoanId(loanId);
    }
    
}

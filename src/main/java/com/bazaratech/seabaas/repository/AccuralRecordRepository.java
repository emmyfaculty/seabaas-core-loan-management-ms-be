package com.bazaratech.seabaas.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import com.bazaratech.seabaas.model.AccuralRecordModel;
import org.springframework.data.jpa.repository.JpaRepository;


@Repository
public interface AccuralRecordRepository extends JpaRepository<AccuralRecordModel, UUID> {
    
    List<AccuralRecordModel> findByLoanId(UUID loanId);

}

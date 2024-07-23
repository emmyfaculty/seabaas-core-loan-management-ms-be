package com.bazaratech.seabaas.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import com.bazaratech.seabaas.model.AccuralRecordModel;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;


@Repository
public interface AccuralRecordRepository extends JpaRepository<AccuralRecordModel, UUID> {
    
    Page<AccuralRecordModel> findByLoanId(UUID loanId, Pageable pageable);

}

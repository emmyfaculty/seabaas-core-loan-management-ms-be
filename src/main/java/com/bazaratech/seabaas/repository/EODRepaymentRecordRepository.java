package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EODRepaymentRecordModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EODRepaymentRecordRepository extends JpaRepository<EODRepaymentRecordModel, UUID> {
    
    //Optional<EODRepaymentRecordModel> findByLoanIdAndRunDatAndStatus(UUID loanId, LocalDate localDate, String status);
}

package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.EODRepaymentRecordModel;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EODRepaymentRecordRepository extends JpaRepository<EODRepaymentRecordModel, UUID> {
    
    //Optional<EODRepaymentRecordModel> findByLoanIdAndRunDatAndStatus(UUID loanId, LocalDate localDate, String status);
}

package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EODRecordRepository extends JpaRepository<EODRecordModel, UUID> {
    
    Optional<EODRecordModel> findByLoanIdAndRunDateAndStatus(UUID loanId, LocalDate localDate, String status);
}

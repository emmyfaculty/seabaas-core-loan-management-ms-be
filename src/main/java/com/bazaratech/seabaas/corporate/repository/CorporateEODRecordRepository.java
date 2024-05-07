package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateEODRecordModel;
import com.bazaratech.seabaas.model.EODRecordModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CorporateEODRecordRepository extends JpaRepository<CorporateEODRecordModel, UUID> {
    
    Optional<CorporateEODRecordModel> findByLoanIdAndRunDateAndStatus(UUID loanId, LocalDate localDate, String status);
}

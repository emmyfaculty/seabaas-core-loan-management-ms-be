package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.model.lms.EODAccrualRecordModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EODAccrualRecordRepository extends JpaRepository<EODAccrualRecordModel, UUID> {

    //Optional<EODAccrualRecordModel> findByLoanIdAndRunDateAndStatus(UUID loanId, LocalDate localDate, EODStatusEnum status);

    @Query("from EODAccrualRecordModel WHERE loanId = :loanId  AND status = 'Successful' AND amount > 0 ORDER BY accrualDate DESC LIMIT 1")
    List<EODAccrualRecordModel> findLastSuccessfulEODAccrual(UUID loanId);

    boolean existsByLoanIdAndAccrualDate(UUID loanId, LocalDate accrualDate);
}

package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.model.lms.EODAccrualRecordModel;
import com.bazaratech.seabaas.model.lms.EODOverdraftRecordModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EODOverdraftRecordRepository extends JpaRepository<EODOverdraftRecordModel, UUID> {
    @Query("from EODOverdraftRecordModel WHERE overdraftContractId = :overdraftContractId  AND status = 'Successful' ORDER BY accrualDate DESC LIMIT 1")
    List<EODOverdraftRecordModel> findLastSuccessfulEODAccrual(UUID overdraftContractId);
}

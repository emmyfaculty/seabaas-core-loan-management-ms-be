package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.OverdraftTransactionModel;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.time.LocalTime;

import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftTransactionRepository extends JpaRepository<OverdraftTransactionModel, UUID> {

        List<OverdraftTransactionModel> findByOverdraftSessionId(UUID overdraftSessionId,  Pageable pageable);  

        @Query("from OverdraftTransactionModel where overdraftContractId = ?1 and dateCreated <= ?2 and dateCreated > ?3 order by dateCreated desc")
        List<OverdraftTransactionModel> findByOverdraftContractId(UUID overdraftSessionId, LocalDateTime startDate, LocalDateTime endDate);  

}

package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.OverdraftTransactionModel;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftTransactionRepository extends JpaRepository<OverdraftTransactionModel, UUID> {

        List<OverdraftTransactionModel> findByOverdraftSessionId(UUID overdraftSessionId,  Pageable pageable);  

        @Query("from OverdraftTransactionModel where overdraftContractId = ?1 order by transactionDate desc")
        List<OverdraftTransactionModel> findByOverdraftContractId(UUID overdraftSessionId,  Pageable pageable);  

}

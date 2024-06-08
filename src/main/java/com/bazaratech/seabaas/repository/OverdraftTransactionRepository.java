package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftTransactionModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftTransactionRepository extends JpaRepository<OverdraftTransactionModel, UUID> {

        List<OverdraftTransactionModel> findAllByOverdraftId(UUID overdraftId);

        List<OverdraftTransactionModel> findAllbyOverdraftSessionId(UUID overdraftSessionId);      

}

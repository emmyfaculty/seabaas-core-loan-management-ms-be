package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.model.OverdraftContractModel;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftContactRepository extends JpaRepository<OverdraftContractModel, UUID> {

        Optional<OverdraftContractModel> findByAccountUUID(UUID accountUUID);

        Optional<OverdraftContractModel> findByAccountUUIDAndStatus(UUID accountUUID, String status);    
        
        List<OverdraftContractModel> findAllByCustomerId(UUID customerId, Pageable pageable);

        Optional<OverdraftContractModel> findByAccountNumberAndStatus(String accountNumber, String status);

        List<OverdraftContractModel> findAllByStatus(String string);

        List<OverdraftContractModel> findAllByInitiatedById(UUID id, Pageable pageable);

        List<OverdraftContractModel> findAllByApprovedById(UUID id, Pageable pageable);

        long countByStatus(String string);

}

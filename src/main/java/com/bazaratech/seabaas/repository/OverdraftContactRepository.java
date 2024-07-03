package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.model.OverdraftContractModel;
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
        
        List<OverdraftContractModel> findAllByCustomerId(UUID customerId);

        Optional<OverdraftContractModel> findByAccountNumberAndStatus(String accountNumber, String status);

        List<OverdraftContractModel> findAllByStatus(String string);

}

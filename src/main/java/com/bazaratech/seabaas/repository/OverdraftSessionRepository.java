package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EODRecordModel;
import com.bazaratech.seabaas.model.OverdraftContractModel;
import com.bazaratech.seabaas.model.OverdraftSessionModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftSessionRepository extends JpaRepository<OverdraftSessionModel, UUID> {  

    List<OverdraftSessionModel> findAllByOverdraftId(UUID overdraftId);

    List<OverdraftSessionModel> findAllByStatus(String status);

    Optional<OverdraftSessionModel> findByOverdraftIdAndStatus(UUID id, String string);
}

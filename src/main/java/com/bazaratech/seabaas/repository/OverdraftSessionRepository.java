package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.model.OverdraftSessionModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
import java.util.List;


@Repository
public interface OverdraftSessionRepository extends JpaRepository<OverdraftSessionModel, UUID> {  

    List<OverdraftSessionModel> findAllByOverdraftId(UUID overdraftId);

    List<OverdraftSessionModel> findAllByStatus(String status);

    Optional<OverdraftSessionModel> findByOverdraftIdAndStatus(UUID id, String status);
}

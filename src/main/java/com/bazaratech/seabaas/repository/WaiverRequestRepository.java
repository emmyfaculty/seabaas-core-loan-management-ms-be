package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.WaiverRequestModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface WaiverRequestRepository extends JpaRepository<WaiverRequestModel, UUID> {
    Optional<WaiverRequestModel> findByRequestId(UUID requestId);
}

package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.WaiverRequestModel;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface WaiverRequestRepository extends JpaRepository<WaiverRequestModel, UUID> {
    Optional<WaiverRequestModel> findByRequestId(UUID requestId);
}

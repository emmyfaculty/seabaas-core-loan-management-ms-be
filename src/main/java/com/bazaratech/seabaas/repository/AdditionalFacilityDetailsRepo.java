package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.AdditionalFacilityDetailsModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AdditionalFacilityDetailsRepo extends JpaRepository<AdditionalFacilityDetailsModel, UUID> {
    List<AdditionalFacilityDetailsModel> findByRequestId(UUID requestId);
}

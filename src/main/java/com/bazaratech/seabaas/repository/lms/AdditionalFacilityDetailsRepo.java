package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.AdditionalFacilityDetailsModel;

import java.util.List;
import java.util.UUID;

@Repository
public interface AdditionalFacilityDetailsRepo extends JpaRepository<AdditionalFacilityDetailsModel, UUID> {
    List<AdditionalFacilityDetailsModel> findByRequestId(UUID requestId);
}

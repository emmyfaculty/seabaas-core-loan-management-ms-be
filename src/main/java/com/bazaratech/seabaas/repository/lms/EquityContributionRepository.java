package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.EquityContributionModel;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EquityContributionRepository extends JpaRepository<EquityContributionModel, UUID> {

    Optional<EquityContributionModel> findEquityByRequestId(UUID requestId);
}

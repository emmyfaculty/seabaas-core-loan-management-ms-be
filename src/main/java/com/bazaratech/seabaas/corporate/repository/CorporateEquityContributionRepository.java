package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateEquityContributionModel;
import com.bazaratech.seabaas.model.EquityContributionModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CorporateEquityContributionRepository extends JpaRepository<CorporateEquityContributionModel, UUID> {
}

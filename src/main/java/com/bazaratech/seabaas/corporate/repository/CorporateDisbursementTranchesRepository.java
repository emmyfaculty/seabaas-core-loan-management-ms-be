package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateDisbursementTranchesModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;

@Repository
public interface CorporateDisbursementTranchesRepository extends JpaRepository<CorporateDisbursementTranchesModel, UUID> {
}

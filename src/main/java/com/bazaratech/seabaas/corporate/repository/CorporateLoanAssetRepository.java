package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateLoanAssetModel;
import com.bazaratech.seabaas.model.LoanAssetModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CorporateLoanAssetRepository extends JpaRepository<CorporateLoanAssetModel, UUID> {
    List<CorporateLoanAssetModel> findByLoanId(UUID loanId);
    Optional<CorporateLoanAssetModel> findByCollateralId(UUID collateralId);
}

package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.LoanAssetModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanAssetRepository extends JpaRepository<LoanAssetModel, UUID> {
    List<LoanAssetModel> findByLoanId(UUID loanId);
    Optional<LoanAssetModel> findByCollateralId(UUID collateralId);
}

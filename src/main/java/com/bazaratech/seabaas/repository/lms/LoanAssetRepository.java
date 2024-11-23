package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.LoanAssetModel;

import java.util.List;
import java.util.UUID;

@Repository
public interface LoanAssetRepository extends JpaRepository<LoanAssetModel, UUID> {
    List<LoanAssetModel> findByLoanId(UUID loanId);
    List<LoanAssetModel> findAllByLoanId(UUID loanId);
    List<LoanAssetModel> findAllByLoanIdAndIsRequestFalse(UUID loanId);
    List<LoanAssetModel> findAllByRequestId(UUID requestId);
    //Optional<LoanAssetModel> findByCollateralId(UUID collateralId);
}

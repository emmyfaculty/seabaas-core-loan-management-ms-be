package com.bazaratech.seabaas.repository.lms;


import com.bazaratech.seabaas.enums.*;
import com.bazaratech.seabaas.model.lms.LoanLiquidationModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanLiquidationRepository extends JpaRepository<LoanLiquidationModel, UUID> {
    Optional<LoanLiquidationModel> findByLoanId(UUID loanId);
    Optional<LoanLiquidationModel> findByLoanIdAndStatusAndLiquidationEvent(UUID loanId, LiquidationStatus status, LiquidationEvent liquidationEvent);
    Optional<LoanLiquidationModel> findByIdAndStatus(UUID id, LiquidationStatus status);
    Optional<LoanLiquidationModel> findByLoanRequestIdAndStatus(UUID id, LiquidationStatus status);
    Optional<LoanLiquidationModel> findByLoanRequestId(UUID requestId);
}

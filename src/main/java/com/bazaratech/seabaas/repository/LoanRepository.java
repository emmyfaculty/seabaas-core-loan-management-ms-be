package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.LoanModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanRepository extends JpaRepository<LoanModel, UUID> {
    List<LoanModel> findByProductIdOrLoanId(UUID product, UUID id);

    List<LoanModel> findByCreatedById(UUID userId);

    Page<LoanModel> findByApplicationStageOrderByApprovedDateDesc(LoanActivityState state, Pageable pageable);

    Optional<LoanModel> findByLoanId(UUID loanId);

    List<LoanModel> findByApprovedByOrderByApprovedDateDesc(String username);
    List<LoanModel> findByApprovedByIdOrderByApprovedDateDesc(UUID userId);

    Page<LoanModel> findByApplicationStage(LoanActivityState loanActivityState, Pageable pageable);
}

package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.LoanActivityState;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.ProductModel;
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

    List<LoanModel> findByCreatedBy(String user);

    Page<LoanModel> findByApplicationStage(LoanActivityState state, Pageable pageable);

    Optional<LoanModel> findByLoanIdAndApplicationStageOrApplicationStage(UUID loanId, LoanActivityState pendingStage, LoanActivityState initialStage);

    Optional<LoanModel> findByLoanId(UUID loanId);

}

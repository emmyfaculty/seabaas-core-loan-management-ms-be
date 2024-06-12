package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.LoanDisbursementModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface LoanDisbursementsRepository extends JpaRepository<LoanDisbursementModel, UUID> {

    List<LoanDisbursementModel> findAllByRequestId(UUID requestId);
    List<LoanDisbursementModel> findAllByLoanId(UUID loanId);
}

package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.LoanTranchModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface LoanDisbursementsRepository extends JpaRepository<LoanTranchModel, UUID> {

    List<LoanTranchModel> findAllByRequestId(UUID requestId);
    List<LoanTranchModel> findAllByLoanId(UUID loanId);
    void deleteAllByLoanId(UUID loanId);
}

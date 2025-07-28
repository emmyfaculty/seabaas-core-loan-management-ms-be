package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.TranchStatus;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanTranchRepository extends JpaRepository<LoanTranchModel, UUID> {

    Optional<LoanTranchModel> findByRequestId(UUID requestId);
    List<LoanTranchModel> findAllByRequestId(UUID requestId);
    Optional<LoanTranchModel> findByLoanId(UUID loanId);
    List<LoanTranchModel> findAllByLoanId(UUID loanId);
    void deleteAllByLoanId(UUID loanId);
    Optional<LoanTranchModel> findByIdAndLoanIdAndTranchStatus(UUID tranchId, UUID loanId, TranchStatus status);
    Optional<LoanTranchModel> findByIdAndTranchStatus(UUID tranchId, TranchStatus status);
}

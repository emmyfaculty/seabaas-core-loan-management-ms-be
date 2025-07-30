package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.LoanAssetModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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

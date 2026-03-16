package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.LoanInterestBatchSummaryModel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LoanInterestBatchSummaryRepository extends JpaRepository<LoanInterestBatchSummaryModel, UUID> {
    Optional<LoanInterestBatchSummaryModel> findByBatchId(String uuid);

}

package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.InterestRateHistoryModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InterestRateHistoryRepository extends JpaRepository<InterestRateHistoryModel, Long> {

    List<InterestRateHistoryModel> findByLoanIdOrderByCreatedTimeDesc(UUID loanId);
}

package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.LoanActivityModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
@Repository
public interface LoanActivityRepository extends JpaRepository<LoanActivityModel, UUID> {

    List<LoanActivityModel> findByLoanIdOrderByDateCreatedAsc(UUID loanId);
}

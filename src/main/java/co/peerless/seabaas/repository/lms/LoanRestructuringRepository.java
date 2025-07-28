package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.RestructuringStatus;
import co.peerless.seabaas.model.lms.LoanRestructuring;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanRestructuringRepository extends JpaRepository<LoanRestructuring, UUID > {
    Optional<LoanRestructuring> findByLoanId(UUID loan);
    @Query("SELECT lr FROM LoanRestructuring lr WHERE lr.loanId = :newLoanIdOrOldLoanId OR lr.oldLoanId = :newLoanIdOrOldLoanId")
    List<LoanRestructuring> findByLoanIdOrOldLoanId(@Param("newLoanIdOrOldLoanId") UUID newLoanIdOrOldLoanId);
    Optional<LoanRestructuring> findByLoanRequestId(UUID loanRequestId);
    Optional<LoanRestructuring> findByLoanIdAndStatus(UUID loanId, RestructuringStatus status);
    Optional<LoanRestructuring> findByLoanRequestIdAndStatus(UUID loanRequestId, RestructuringStatus status);
    Optional<LoanRestructuring> findByOldLoanIdAndStatus(UUID loanId, RestructuringStatus status);
}

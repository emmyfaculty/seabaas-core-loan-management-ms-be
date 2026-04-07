package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.DisbursementStatusEnum;
import co.peerless.seabaas.enums.LoanStatus;
import co.peerless.seabaas.enums.TranchStatus;
import co.peerless.seabaas.model.lms.LoanTranchModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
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

    List<LoanTranchModel> findAllByRequestIdOrderByTranchIdAsc(UUID requestId);

    @Query("""
            SELECT t
            FROM LoanTranchModel t
            WHERE t.disbursementStatus = :disbursementStatus
              AND t.scheduledDisbursementDate IS NOT NULL
              AND t.scheduledDisbursementDate <= :cutoffDateTime
              AND EXISTS (
                    SELECT 1
                    FROM LoanRequestModel lr
                    WHERE lr.requestId = t.requestId
                      AND lr.status IN :loanStatuses
                      AND lr.loanTypeName IN :loanTypes
                      AND lr.loanAccount IS NOT NULL
              )
            ORDER BY t.requestId, t.tranchId
            """)
    List<LoanTranchModel> findAllDuePendingScheduledDisbursements(
            @Param("loanStatuses") List<LoanStatus> loanStatuses,
            @Param("loanTypes") List<String> loanTypes,
            @Param("disbursementStatus") DisbursementStatusEnum disbursementStatus,
            @Param("cutoffDateTime") LocalDateTime cutoffDateTime
    );
}

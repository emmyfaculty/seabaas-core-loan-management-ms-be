package co.peerless.seabaas.repository.lms;


import co.peerless.seabaas.enums.LiquidationEvent;
import co.peerless.seabaas.enums.LiquidationStatus;
import co.peerless.seabaas.model.lms.LoanLiquidationModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoanLiquidationRepository extends JpaRepository<LoanLiquidationModel, UUID> {
    Optional<LoanLiquidationModel> findByLoanId(UUID loanId);
    Optional<LoanLiquidationModel> findByLoanIdAndStatusAndLiquidationEvent(UUID loanId, LiquidationStatus status, LiquidationEvent liquidationEvent);
    Optional<LoanLiquidationModel> findByIdAndStatus(UUID id, LiquidationStatus status);
    Optional<LoanLiquidationModel> findByLoanRequestIdAndStatus(UUID id, LiquidationStatus status);
    Optional<LoanLiquidationModel> findByLoanRequestId(UUID requestId);

    //order by desc lm_date_created
    @Query(value = "SELECT * FROM lm_loan_liquidation " +
            "WHERE lm_loan_request_id = :loanRequestId " +
            "AND lm_liquidation_event = :liquidationEvent " +
            "AND lm_liquidation_status = :status " +
            "ORDER BY lm_date_created DESC", nativeQuery = true)
    List<LoanLiquidationModel> findAllByLoanRequestIdAndLiquidationEventAndLiquidationStatusNative(
            @Param("loanRequestId") UUID loanRequestId,
            @Param("liquidationEvent") String liquidationEvent,
            @Param("status") String status
    );


}

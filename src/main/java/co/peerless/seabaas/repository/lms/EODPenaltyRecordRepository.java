package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.model.lms.EODPenaltyRecordModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface EODPenaltyRecordRepository extends JpaRepository<EODPenaltyRecordModel, UUID> {

    @Query("from EODPenaltyRecordModel WHERE loanId = :loanId  AND status = 'Successful' AND penalty > 0 ORDER BY accrualDate DESC LIMIT 1")
    List<EODPenaltyRecordModel> findLastSuccessfulEODAccrual(UUID loanId);

    boolean existsByRepaymentScheduleIdAndAccrualDate(UUID repaymentScheduleId, LocalDate accrualDate);
}

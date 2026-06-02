package co.peerless.seabaas.repository.lms;

import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;


@Repository
public interface LoanRepaymentScheduleRepository extends JpaRepository<LoanRepaymentScheduleModel, UUID> {
    
    @Query("from LoanRepaymentScheduleModel where loanId = ?1 and isDeleted = false")
    List<LoanRepaymentScheduleModel> findByLoanId(UUID loanId);

    @Query("from LoanRepaymentScheduleModel where loanId = ?1 and isDeleted = false order by dueDate asc")
    List<LoanRepaymentScheduleModel> findByLoanIdOrderByDueDateAsc(UUID loanId);

    Optional<LoanRepaymentScheduleModel> findFirstByLoanIdAndIsDeletedFalseOrderByDueDateAsc(UUID loanId);

    @Query("from LoanRepaymentScheduleModel where loanId = ?1 and scheduleStartDate <= ?2 AND paymentStatus = ?3 and isDeleted = false ORDER BY dueDate ASC")
    List<LoanRepaymentScheduleModel> findByLoanIdAndScheduleStartDateAndPaymentStatus(UUID loanId, LocalDate scheduleStartDate, LoanRepaymentStatus paymentStatus);

    @Query(value = """
            SELECT lrsm.* FROM lm_loan_repayment_schedule lrsm LEFT JOIN lm_loan lm ON lrsm.lm_loan_id = lm.lm_id
                WHERE lrsm.lm_payment_status IN ('DUE', 'LATE', 'PARTIALLY_PAID')
                AND lrsm.lm_is_deleted = false AND lm.lm_status NOT IN ('CLOSED_WITHDRAWN','CLOSED_REJECTED',
                    'CLOSED_PAID_OFF', 'CLOSED_WRITTEN_OFF', 'CLOSED_RESCHEDULED')
            """, nativeQuery = true)
    List<LoanRepaymentScheduleModel> findAllUnpaidSchedules();

    @Query(value = "SELECT COUNT(DISTINCT lm_loan_id) FROM lm_loan_repayment_schedule WHERE lm_due_date >= ? AND lm_is_deleted = false", nativeQuery = true)
    int countAllSchedulesForInterestAccrual(LocalDate coreBankingDate);

    @Query("SELECT COUNT(id) FROM LoanRepaymentScheduleModel where paymentStatus in ('DUE', 'LATE', 'PARTIALLY_PAID') and isDeleted = false")
    int countAllUnpaidSchedules();

    @Query("from LoanRepaymentScheduleModel where paymentStatus NOT IN ('PAID', 'PART_LIQUIDATION', 'FULL_LIQUIDATION', 'RESCHEDULED') and isDeleted = false")
    List<LoanRepaymentScheduleModel> findAllUnpaidSchedulesIncludeNotDue();

    @Query("from LoanRepaymentScheduleModel where paymentStatus NOT IN ('PAID', 'PART_LIQUIDATION','FULL_LIQUIDATION', 'RESCHEDULED') and loanId = ?1 and isDeleted = false order by dueDate ASC") //Sort in desc order
    List<LoanRepaymentScheduleModel> findAllUnpaidSchedulesIncludeNotDueAndPartiallyPaidByLoanId(UUID loanId);

    @Transactional
    @Modifying
    @Query("""
            Update LoanRepaymentScheduleModel
            set isDeleted = true
            where loanId = ?1
              and (
                    paymentStatus is null
                    or (
                        paymentStatus != 'PAID'
                        and paymentStatus != 'PARTIALLY_PAID'
                        and paymentStatus != 'LATE'
                    )
              )
            """)
    void deleteByLoanId(UUID loanId);

    @Transactional
    @Modifying
    @Query("""
            Update LoanRepaymentScheduleModel
            set isDeleted = true
            where loanId = ?1
              and (
                    paymentStatus is null
                    or paymentStatus NOT IN ('PAID', 'FULL_LIQUIDATION', 'RESCHEDULED')
              )
            """)
    void deleteNonFullyPaidByLoanId(UUID loanId);

    @Transactional
    @Modifying
    // Delete future schedules. We key off paymentStatus because it is what EOD/liquidation flows update.
    // Historical data sometimes has NULL paymentStatus for NOT_DUE rows, so we treat NULL as NOT_DUE.
    @Query("Update LoanRepaymentScheduleModel set isDeleted = true where loanId = ?1 and (loanStatus = 'NOT_DUE' or loanStatus is null)")
    void deleteNotDueByLoanId(UUID loanId);

    @Query("from LoanRepaymentScheduleModel where loanId = ?1 and dueDate < ?2 and isDeleted = false")
    List<LoanRepaymentScheduleModel> findByLoanIdAndDueDateBefore(UUID loanId, LocalDateTime now);

    @Query("from LoanRepaymentScheduleModel where paymentStatus = ?1 and isDeleted = false")
    Iterable<LoanModel> findAllByPaymentStatus(LoanRepaymentStatus status);

    @Query("from LoanRepaymentScheduleModel where paymentStatus NOT IN ('PAID', 'PART_LIQUIDATION', 'FULL_LIQUIDATION', 'RESCHEDULED') and loanId = ?1 order by dueDate ASC limit 1")
    Optional<LoanRepaymentScheduleModel> findOldestUnpaidSchedule(UUID loanId);

    @Query("from LoanRepaymentScheduleModel where paymentStatus NOT IN ('PAID', 'PART_LIQUIDATION', 'FULL_LIQUIDATION', 'RESCHEDULED') and loanId = ?1 order by dueDate ASC ")
    Optional<List<LoanRepaymentScheduleModel>> findAllUnpaidScheduleByLoanId(UUID loanId);

    @Query("SELECT lr FROM LoanRepaymentScheduleModel lr  WHERE lr.paymentStatus IN ('LATE', 'DUE', 'PARTIALLY_PAID') AND lr.loanId = :loanId AND isDeleted = false AND lr.dueDate < :todayDate order by lr.dueDate ASC limit 1")
    Optional<LoanRepaymentScheduleModel> findOldestDueUnpaidSchedule(@Param("loanId") UUID loanId, @Param("todayDate")LocalDate todayDate);

    @Query("from LoanRepaymentScheduleModel where loanId = ?1 and isDeleted = false order by dueDate desc limit 1")
    LoanRepaymentScheduleModel findLastRepaymentSchedule(UUID loanId);

    @Query("""
            select sum(interestAccrued)
            from LoanRepaymentScheduleModel
            where loanId = ?1
              and isDeleted = false
              and (
                    paymentStatus is null
                    or paymentStatus NOT IN ('PAID', 'PART_LIQUIDATION', 'FULL_LIQUIDATION', 'RESCHEDULED')
              )
            """)
    BigDecimal getAccruedInterestSum(UUID loanId);

    @Query("from LoanRepaymentScheduleModel where loanId = ?1 and paymentStatus = ?2 and isDeleted = false order by dueDate asc")
    List<LoanRepaymentScheduleModel> findAllByLoanIdAndPaymentStatusOrderByDueDateAsc(UUID loanId, LoanRepaymentStatus status);

    @Transactional
    @Query("from LoanRepaymentScheduleModel where paymentStatus NOT IN ('PAID', 'PART_LIQUIDATION', 'FULL_LIQUIDATION', 'RESCHEDULED', 'DUE') and loanId = ?1 and isDeleted = false order by dueDate ASC ")
    Optional<List<LoanRepaymentScheduleModel>> findAllUnpaidScheduleByLoanIdAndIsDeleted(UUID loanId);

    @Query("SELECT s FROM LoanRepaymentScheduleModel s " +
            "WHERE s.paymentStatus NOT IN ('PAID', 'PART_LIQUIDATION', 'FULL_LIQUIDATION', 'RESCHEDULED', 'DUE', 'PARTIALLY_PAID') " +
            "AND s.loanId = :loanId " +
            "AND s.isDeleted = false " +
            "AND s.dueDate >= :recalculationStartDate " +
            "ORDER BY s.dueDate ASC")
    Page<LoanRepaymentScheduleModel> findUnpaidSchedulesByLoanIdPaged(
            @Param("loanId") UUID loanId,
            @Param("recalculationStartDate") LocalDate recalculationStartDate,
            Pageable pageable);


    @Query("SELECT s FROM LoanRepaymentScheduleModel s " +
            "WHERE s.loanStatus = 'NOT_DUE' " +
            "AND s.loanId = :loanId " +
            "AND s.isDeleted = false " +
            "AND s.dueDate >= :recalculationStartDate " +
            "ORDER BY s.dueDate ASC")
    Page<LoanRepaymentScheduleModel> findUnpaidSchedulesByLoanIdAndNotDuePaged(
            @Param("loanId") UUID loanId,
            @Param("recalculationStartDate") LocalDate recalculationStartDate,
            Pageable pageable);

    @Query("SELECT s.outstandingPrincipalBalance FROM LoanRepaymentScheduleModel s " +
            "WHERE s.loanId = :loanId " +
            "AND s.isDeleted = false " +
            "AND s.dueDate < :recalculationStartDate " +
            "ORDER BY s.dueDate DESC LIMIT 1")
    Optional<BigDecimal> findLastOutstandingPrincipalBefore(
            @Param("loanId") UUID loanId,
            @Param("recalculationStartDate") LocalDate recalculationStartDate);

    @Query(value = """
            SELECT lrs.* FROM lm_loan_repayment_schedule lrs
            INNER JOIN lm_loan l ON lrs.lm_loan_id = l.lm_id
            WHERE l.lm_status = 'DISBURSED'
            AND lrs.lm_due_date = :businessDate
            AND lrs.lm_is_deleted = false
            """, nativeQuery = true)
    List<LoanRepaymentScheduleModel> findSchedulesDueOnBusinessDateForDisbursedLoans(@Param("businessDate") LocalDate businessDate);

    @Query(value = """
            SELECT lrs.*
            FROM lm_loan_repayment_schedule lrs
            WHERE (
                    lrs.lm_payment_status IS NULL
                    OR lrs.lm_payment_status NOT IN ('PAID', 'RESCHEDULED')
                    OR lrs.lm_loan_status IS NULL
                    OR lrs.lm_loan_status <> 'NOT_DUE'
            )
            AND (
                    (lrs.lm_interest_accrued IS NOT NULL AND lrs.lm_interest_accrued <> 0)
                    OR (lrs.lm_penalty IS NOT NULL AND lrs.lm_penalty <> 0)
            )
            AND lrs.lm_loan_id = :loanId
            AND lrs.lm_is_deleted = false
            ORDER BY lrs.lm_due_date ASC
            """, nativeQuery = true)
    List<LoanRepaymentScheduleModel> findAllDueAndUnpaidScheduleWithInterestAccruedByLoanId(@Param("loanId") UUID loanId);

}

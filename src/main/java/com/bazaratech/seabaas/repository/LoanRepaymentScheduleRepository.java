package com.bazaratech.seabaas.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;


@Repository
public interface LoanRepaymentScheduleRepository extends JpaRepository<LoanRepaymentScheduleModel, UUID> {
    
    List<LoanRepaymentScheduleModel> findByLoanId(UUID loanId);

    List<LoanRepaymentScheduleModel> findByLoanIdOrderByDueDateAsc(UUID loanId);

    @Query("from LoanRepaymentScheduleModel where paymentStatus in ('NOT_DUE','DUE', 'LATE', 'PARTIALLY_PAID') and loanId = ?1 and scheduleStartDate <= ?2")
    List<LoanRepaymentScheduleModel> findByLoanIdAndScheduleStartDateAndPaymentStatus(UUID loanId, LocalDate scheduleStartDate);

    @Query("from LoanRepaymentScheduleModel where paymentStatus in ('DUE', 'LATE', 'PARTIALLY_PAID')")
    List<LoanRepaymentScheduleModel> findAllUnpaidSchedules();

    @Query("from LoanRepaymentScheduleModel where paymentStatus !='PAID'")
    List<LoanRepaymentScheduleModel> findAllUnpaidSchedulesIncludeNotDue();



    @Query("SELECT COUNT(id) FROM LoanRepaymentScheduleModel where paymentStatus in ('DUE', 'LATE', 'PARTIALLY_PAID')")
    long countAllUnpaidSchedules();

    @Transactional
    @Modifying
    @Query("Delete from LoanRepaymentScheduleModel where loanId = ?1 and paymentStatus != 'PAID' and paymentStatus != 'PARTIAL_PAID' and paymentStatus != 'LATE'")
    void deleteByLoanId(UUID loanId);

    List<LoanRepaymentScheduleModel> findByLoanIdAndDueDateBefore(UUID loanId, LocalDateTime now);

    Iterable<LoanModel> findAllByPaymentStatus(LoanRepaymentStatus status);

    @Query("from LoanRepaymentScheduleModel where paymentStatus != 'PAID' and loanId = ?1 order by dueDate desc limit 1")
    LoanRepaymentScheduleModel findOldestUnpaidSchedule(UUID loanId);

    @Query("SELECT lr FROM LoanRepaymentScheduleModel lr  WHERE lr.paymentStatus IN ('LATE', 'DUE', 'PARTIALLY_PAID') AND lr.loanId = :loanId AND lr.dueDate < :todayDate order by lr.dueDate ASC limit 1")
    Optional<LoanRepaymentScheduleModel> findOldestDueUnpaidSchedule(@Param("loanId") UUID loanId, @Param("todayDate")LocalDate todayDate);

    @Query("from LoanRepaymentScheduleModel where loanId = ?1 order by dueDate desc limit 1")
    LoanRepaymentScheduleModel findLastRepaymentSchedule(UUID loanId);

    @Query("select sum(interestAccrued) from LoanRepaymentScheduleModel where paymentStatus != 'PAID' and loanId = ?1")
    BigDecimal getAccruedInterestSum(UUID loanId);

    List<LoanRepaymentScheduleModel> findAllByLoanIdAndPaymentStatusOrderByDueDateAsc(UUID loanId, LoanRepaymentStatus status);

}

package com.bazaratech.seabaas.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.TempLoanRepaymentScheduleModel;


@Repository
public interface TempLoanRepaymentScheduleRepository extends JpaRepository<TempLoanRepaymentScheduleModel, UUID> {
    
    List<TempLoanRepaymentScheduleModel> findByLoanId(UUID loanId);

    List<TempLoanRepaymentScheduleModel> findByLoanIdOrderByDueDateAsc(UUID loanId);

    Iterable<TempLoanRepaymentScheduleModel> findAllByPaymentStatusAndDueDateBefore(LoanRepaymentStatus status, LocalDateTime date);

    @Query("from LoanRepaymentScheduleModel where paymentStatus != 'PAID'")
    Iterable<TempLoanRepaymentScheduleModel> findAllUnpaidSchedules();

    @Transactional
    @Modifying
    @Query("Delete from LoanRepaymentScheduleModel where loanId = ?1 and paymentStatus != 'PAID' and paymentStatus != 'PARTIAL_PAID'")
    void deleteByLoanId(UUID loanId);

    List<TempLoanRepaymentScheduleModel> findByLoanIdAndDueDateBefore(UUID loanId, LocalDateTime now);

    Iterable<LoanModel> findAllByPaymentStatus(LoanRepaymentStatus status);


}

package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateLoanModel;
import com.bazaratech.seabaas.corporate.models.CorporateLoanRepaymentScheduleModel;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;


@Repository
public interface CorporateLoanRepaymentScheduleRepository extends JpaRepository<CorporateLoanRepaymentScheduleModel, UUID> {
    
    List<CorporateLoanRepaymentScheduleModel> findByLoanId(UUID loanId);

    List<CorporateLoanRepaymentScheduleModel> findByLoanIdOrderByDueDateAsc(UUID loanId);

    Iterable<CorporateLoanRepaymentScheduleModel> findAllByPaymentStatusAndDueDateBefore(LoanRepaymentStatus status, LocalDateTime date);

    @Query("from CorporateLoanRepaymentScheduleModel where paymentStatus != 'PAID'")
    Iterable<CorporateLoanRepaymentScheduleModel> findAllUnpaidSchedules();

    @Transactional
    @Modifying
    @Query("Delete from CorporateLoanRepaymentScheduleModel where loanId = ?1")
    void deleteByLoanId(UUID loanId);

    List<CorporateLoanRepaymentScheduleModel> findByLoanIdAndDueDateBefore(UUID loanId, LocalDateTime now);

    Iterable<CorporateLoanModel> findAllByPaymentStatus(LoanRepaymentStatus status);


}

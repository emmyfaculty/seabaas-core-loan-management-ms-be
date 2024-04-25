package com.bazaratech.seabaas.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;

@Repository
public interface LoanRepaymentScheduleRepository extends JpaRepository<LoanRepaymentScheduleModel, UUID> {
    
    List<LoanRepaymentScheduleModel> findByLoanId(UUID loanId);

    Iterable<LoanRepaymentScheduleModel> findAllByPaymentStatusAndDueDateBefore(LoanRepaymentStatus status, LocalDateTime date);

    List<LoanRepaymentScheduleModel> findByLoanIdAndDueDateBefore(UUID loanId, LocalDateTime now);

    Iterable<LoanModel> findAllByPaymentStatus(LoanRepaymentStatus status);


}

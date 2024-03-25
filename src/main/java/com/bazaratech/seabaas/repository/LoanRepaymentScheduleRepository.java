package com.bazaratech.seabaas.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;

@Repository
public interface LoanRepaymentScheduleRepository extends JpaRepository<LoanRepaymentScheduleModel, UUID> {
    
    List<LoanRepaymentScheduleModel> findByLoanId(UUID loanId);


}

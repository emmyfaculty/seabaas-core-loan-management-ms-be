package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.LoanActivityModel;

import java.util.List;
import java.util.UUID;
@Repository
public interface LoanActivityRepository extends JpaRepository<LoanActivityModel, UUID> {

    List<LoanActivityModel> findByLoanIdOrderByDateCreatedAsc(UUID loanId);
}

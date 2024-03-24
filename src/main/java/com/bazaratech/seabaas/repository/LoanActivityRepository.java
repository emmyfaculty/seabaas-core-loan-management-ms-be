package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.LoanActivityModel;
import com.bazaratech.seabaas.model.LoanModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Repository;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.UUID;
@Repository
public interface LoanActivityRepository extends JpaRepository<LoanActivityModel, UUID> {
    void deleteByLoanId(LoanModel loan);

    List<LoanActivityModel> findAllByLoanId(UUID loanId);
}

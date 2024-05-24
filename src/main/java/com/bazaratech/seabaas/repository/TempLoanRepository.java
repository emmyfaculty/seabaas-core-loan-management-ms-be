package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.TempLoan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TempLoanRepository extends JpaRepository<TempLoan, UUID> {
    List<TempLoan> findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(UUID product, UUID id, RequestStatusEnum requestStatus);
    Optional<TempLoan> findByLoanIdAndStatus(UUID id, LoanStatus status);
    Optional<LoanModel> findByLoanId(UUID loanId);
}

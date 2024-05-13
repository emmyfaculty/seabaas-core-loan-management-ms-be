package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.TempLoanModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TempLoanRepository extends JpaRepository<TempLoanModel, UUID> {
    List<TempLoanModel> findByProductIdOrLoanIdAndRequestStatusOrderByDateCreatedDesc(UUID product, UUID id, RequestStatusEnum requestStatus);
    Optional<TempLoanModel> findByLoanIdAndStatus(UUID id, LoanStatus status);
    Optional<LoanModel> findByLoanId(UUID loanId);
}

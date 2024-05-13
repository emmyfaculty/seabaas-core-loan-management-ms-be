package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.EquityContributionModel;
import com.bazaratech.seabaas.model.LoanModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface EquityContributionRepository extends JpaRepository<EquityContributionModel, UUID> {

    Optional<EquityContributionModel> findEquityByLoanId(LoanModel loanId);
}

package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.ChargeModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChargeModelRepository extends JpaRepository<ChargeModel, UUID> {
    Optional<ChargeModel> findByChargeId(UUID chargeId);
    Optional<ChargeModel> findByName(final String name);
    void deleteByChargeId(UUID chargeId);
    List<ChargeModel> findAllByLoanRequestId(UUID loanRequestId);
    List<ChargeModel> findAllByLoanId(UUID loanId);
}

package com.bazaratech.seabaas.repository.lms;

import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.ChargeModel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChargeModelRepository extends JpaRepository<ChargeModel, UUID> {
    @Query("FROM ChargeModel c WHERE c.chargeId = :chargeId AND c.isDeleted = false")
    Optional<ChargeModel> findByChargeId(UUID chargeId);
    @Query("FROM ChargeModel c WHERE c.loanRequestId = :loanRequestId AND c.isDeleted = false")
    List<ChargeModel> findAllByLoanRequestId(UUID loanRequestId);
    @Query("FROM ChargeModel c WHERE c.loanId = :loanId AND c.isDeleted = false")
    List<ChargeModel> findAllByLoanId(UUID loanId);

    @Transactional
    @Modifying
    @Query("UPDATE ChargeModel c SET c.isDeleted = true WHERE c.chargeId = :chargeId")
    int markAsDeletedByChargeId(@Param("chargeId") UUID chargeId);
}

package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.ChargeModel;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChargeModelRepository extends JpaRepository<ChargeModel, UUID> {
    Optional<ChargeModel> findByChargeIdAndIsDeleted(UUID chargeId, boolean isDeleted);
    Optional<ChargeModel> findByNameAndIsDeleted(final String name, boolean isDeleted);
    List<ChargeModel> findAllByLoanRequestIdAndIsDeleted(UUID loanRequestId, boolean isDeleted);
    List<ChargeModel> findAllByLoanIdAndIsDeleted(UUID loanId, boolean isDeleted);

    @Transactional
    @Modifying
    @Query("UPDATE ChargeModel c SET c.isDeleted = true WHERE c.chargeId = :chargeId")
    int markAsDeletedByChargeId(@Param("chargeId") UUID chargeId);
}

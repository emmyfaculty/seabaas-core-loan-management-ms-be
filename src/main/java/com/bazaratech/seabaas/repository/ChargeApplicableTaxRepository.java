package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.ChargeApplicableTaxModel;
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
public interface ChargeApplicableTaxRepository extends JpaRepository<ChargeApplicableTaxModel, UUID> {
    Optional<ChargeApplicableTaxModel> findByChargeIdAndIsDeleted(UUID chargeId, boolean isDeleted);
    List<ChargeApplicableTaxModel> findAllByChargeIdAndIsDeleted(UUID chargeId, boolean isDeleted);

    @Modifying
    @Transactional
    @Query("UPDATE ChargeApplicableTaxModel c SET c.isDeleted = true WHERE c.chargeId = :chargeId AND c.taxId = :taxId ")
    int markAsDeletedByTaxIdAndChargeId(@Param("chargeId") UUID chargeId, @Param("taxId") UUID taxId);

    @Modifying
    @Transactional
    @Query("UPDATE ChargeApplicableTaxModel c SET c.isDeleted = true WHERE c.chargeId = :chargeId ")
    int markAsDeletedAllByChargeId(@Param("chargeId") UUID chargeId);
}

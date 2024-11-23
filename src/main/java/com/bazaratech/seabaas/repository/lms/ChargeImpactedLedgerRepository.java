package com.bazaratech.seabaas.repository.lms;

import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.ChargeImpactedLedgerModel;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChargeImpactedLedgerRepository extends JpaRepository<ChargeImpactedLedgerModel, UUID> {

    @Query("FROM ChargeImpactedLedgerModel c WHERE c.chargeId = :chargeId AND c.isDeleted = false")
    List<ChargeImpactedLedgerModel> findAllByChargeId(UUID chargeId);

    @Transactional
    @Modifying
    @Query("UPDATE ChargeImpactedLedgerModel c SET c.isDeleted = true WHERE c.ledgerId = :ledgerId AND c.chargeId = :chargeId")
    int markAsDeletedByLedgerIdAndChargeId(@Param("ledgerId") UUID ledgerId, @Param("chargeId") UUID chargeId);

    @Transactional
    @Modifying
    @Query("UPDATE ChargeImpactedLedgerModel c SET c.isDeleted = true WHERE c.chargeId = :chargeId")
    int markAsDeletedAllByChargeId(@Param("chargeId") UUID chargeId);
}

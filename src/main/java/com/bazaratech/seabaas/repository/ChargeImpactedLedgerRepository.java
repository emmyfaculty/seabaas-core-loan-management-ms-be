package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.ChargeImpactedLedgerModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface ChargeImpactedLedgerRepository extends JpaRepository<ChargeImpactedLedgerModel, UUID> {
    List<ChargeImpactedLedgerModel> findAllByChargeId(UUID chargeId);
    void deleteByLedgerIdAndChargeId(UUID ledgerId, UUID chargeId);
    void deleteAllByChargeId(UUID chargeId);
}

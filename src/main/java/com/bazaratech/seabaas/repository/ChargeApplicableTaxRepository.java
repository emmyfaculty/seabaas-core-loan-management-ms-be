package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.ChargeApplicableTaxModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChargeApplicableTaxRepository extends JpaRepository<ChargeApplicableTaxModel, UUID> {
    Optional<ChargeApplicableTaxModel> findByChargeId(UUID chargeId);
    List<ChargeApplicableTaxModel> findAllByChargeId(UUID chargeId);
    void deleteByTaxIdAndChargeId(UUID taxId, UUID chargeId);
    void deleteAllByChargeId(UUID chargeId);
}

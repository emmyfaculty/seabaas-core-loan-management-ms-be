package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.ChargeValueModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChargeValueRepository extends JpaRepository<ChargeValueModel, UUID> {
    Optional<ChargeValueModel> findByChargeId(UUID chargeId);
    List<ChargeValueModel> findAllByChargeId(UUID chargeId);
    void deleteAllByChargeId(UUID chargeId);
    void deleteByChargeValueIdAndChargeId(UUID chargeValueId, UUID chargeId);
}

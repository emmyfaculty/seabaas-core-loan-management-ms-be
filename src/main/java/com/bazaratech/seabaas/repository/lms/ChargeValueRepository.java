package com.bazaratech.seabaas.repository.lms;

import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.ChargeValueModel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChargeValueRepository extends JpaRepository<ChargeValueModel, UUID> {
    Optional<ChargeValueModel> findByChargeIdAndIsDeleted(UUID chargeId, boolean isDeleted);
    @Query("FROM ChargeValueModel c WHERE c.chargeId = :chargeId AND c.isDeleted = false ")
    List<ChargeValueModel> findAllByChargeId(UUID chargeId);

    @Transactional
    @Modifying
    @Query("UPDATE ChargeValueModel c SET c.isDeleted = true WHERE c.chargeId = :chargeId")
    int markAsDeletedAllByChargeId(@Param("chargeId") UUID chargeId);

    @Transactional
    @Modifying
    @Query("UPDATE ChargeValueModel c SET c.isDeleted = true WHERE c.chargeId = :chargeId AND c.chargeValueId = :chargeValueId")
    int markAsDeletedByChargeValueIdAndChargeId(@Param("chargeValueId") UUID chargeValueId, @Param("chargeId") UUID chargeId);
}

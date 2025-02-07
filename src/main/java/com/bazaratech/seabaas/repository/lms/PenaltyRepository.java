package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.ChargeAndTax;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;


@Repository
public interface PenaltyRepository extends JpaRepository<ChargeAndTax, UUID> {
}
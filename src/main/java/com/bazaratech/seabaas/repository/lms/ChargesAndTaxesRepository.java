package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.ChargeAndTaxModel;

import java.util.UUID;

@Repository
public interface ChargesAndTaxesRepository extends JpaRepository<ChargeAndTaxModel, UUID> {
}

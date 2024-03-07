package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.DisbursementMethodModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface DisbursementMethodRepository extends JpaRepository<DisbursementMethodModel, UUID> {
}

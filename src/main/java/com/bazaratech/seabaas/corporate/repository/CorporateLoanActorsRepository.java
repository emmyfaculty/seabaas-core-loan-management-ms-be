package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateLoanActorModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CorporateLoanActorsRepository extends JpaRepository<CorporateLoanActorModel, UUID> {
}

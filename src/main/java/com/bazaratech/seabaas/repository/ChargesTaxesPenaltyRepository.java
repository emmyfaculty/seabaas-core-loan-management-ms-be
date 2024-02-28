package com.bazaratech.seabaas.repository;

import java.util.List;
import java.util.UUID;

import com.bazaratech.seabaas.model.ChargesTaxesPenaltyModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ChargesTaxesPenaltyRepository extends JpaRepository<ChargesTaxesPenaltyModel, String> {
    
}

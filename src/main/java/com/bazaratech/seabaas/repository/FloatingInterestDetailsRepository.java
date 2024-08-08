package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.FloatingInterestDetailsModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.UUID;

@Repository
public interface FloatingInterestDetailsRepository extends JpaRepository<FloatingInterestDetailsModel, UUID> {

    Collection<FloatingInterestDetailsModel> findByProductId(UUID productId);
}

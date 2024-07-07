package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.CustomerGroupObligorLimitModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerGroupObligorLimitRepository extends JpaRepository<CustomerGroupObligorLimitModel, UUID> {

    Optional<CustomerGroupObligorLimitModel> findByCustomerGroupId(String customerGroupId);

}

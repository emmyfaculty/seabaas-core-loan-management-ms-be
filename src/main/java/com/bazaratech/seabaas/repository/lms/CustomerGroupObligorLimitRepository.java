package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.CustomerGroupObligorLimitModel;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerGroupObligorLimitRepository extends JpaRepository<CustomerGroupObligorLimitModel, UUID> {

    Optional<CustomerGroupObligorLimitModel> findByCustomerGroupId(String customerGroupId);

}

package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.ChargeValueModel;
import com.bazaratech.seabaas.model.lms.CustomerObligorLimitModel;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerObligorLimitRepository extends JpaRepository<CustomerObligorLimitModel, UUID> {

    Optional<CustomerObligorLimitModel> findByCustomerId(String customerId);

}

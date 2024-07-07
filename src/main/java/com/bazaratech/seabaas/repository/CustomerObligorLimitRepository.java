package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.ChargeValueModel;
import com.bazaratech.seabaas.model.CustomerObligorLimitModel;
import com.bazaratech.seabaas.model.EODRecordModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CustomerObligorLimitRepository extends JpaRepository<CustomerObligorLimitModel, UUID> {

    Optional<CustomerObligorLimitModel> findByCustomerId(String customerId);

}

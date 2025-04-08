package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.RepaymentDetailsModel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RepaymentDetailsRepository extends JpaRepository<RepaymentDetailsModel, UUID> {
    boolean existsByRequestId(String requestId);
}

package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.OverPaymentScheduleModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;
@Repository
public interface OverPaymentScheduleRepository extends JpaRepository<OverPaymentScheduleModel, UUID> {
}

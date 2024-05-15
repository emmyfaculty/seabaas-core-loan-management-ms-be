package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.LoanDisbursementModel;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface LoanDisbursementsRepository extends JpaRepository<LoanDisbursementModel, UUID> {
}

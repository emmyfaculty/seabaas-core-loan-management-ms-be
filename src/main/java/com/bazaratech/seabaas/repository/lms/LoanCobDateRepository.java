package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.model.lms.LoanCobDate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LoanCobDateRepository extends JpaRepository<LoanCobDate, UUID> {
}

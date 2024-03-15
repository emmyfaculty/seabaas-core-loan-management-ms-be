package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.ProductModel;
import com.bazaratech.seabaas.model.SystemEventsAuditModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SystemEventsAuditRepository extends JpaRepository<SystemEventsAuditModel, UUID> {
    List<SystemEventsAuditModel> findByLoanIdOrderByDateCreatedDesc(UUID loanId);
}

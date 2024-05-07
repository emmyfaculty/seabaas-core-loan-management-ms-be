package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateSystemEventsAuditModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CorporateSystemEventsAuditRepository extends JpaRepository<CorporateSystemEventsAuditModel, UUID> {
    List<CorporateSystemEventsAuditModel> findByLoanIdOrderByDateCreatedDesc(UUID loanId);
}

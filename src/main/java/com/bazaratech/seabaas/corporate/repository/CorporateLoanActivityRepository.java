package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateLoanActivityModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
@Repository
public interface CorporateLoanActivityRepository extends JpaRepository<CorporateLoanActivityModel, UUID> {

    List<CorporateLoanActivityRepository> findByLoanIdOrderByDateCreatedAsc(UUID loanId);
}

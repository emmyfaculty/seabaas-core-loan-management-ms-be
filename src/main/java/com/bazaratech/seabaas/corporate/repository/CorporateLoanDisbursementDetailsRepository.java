package com.bazaratech.seabaas.corporate.repository;

import com.bazaratech.seabaas.corporate.models.CorporateDisburseLoanDetailsModel;
import com.bazaratech.seabaas.model.DisburseLoanDetailsModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;

@Repository
public interface CorporateLoanDisbursementDetailsRepository extends JpaRepository<CorporateDisburseLoanDetailsModel, UUID> {
}

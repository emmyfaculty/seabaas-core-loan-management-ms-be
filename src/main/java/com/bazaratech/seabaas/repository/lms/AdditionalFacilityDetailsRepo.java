package com.bazaratech.seabaas.repository.lms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bazaratech.seabaas.model.lms.AdditionalFacilityDetailsModel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AdditionalFacilityDetailsRepo extends JpaRepository<AdditionalFacilityDetailsModel, UUID> {
    List<AdditionalFacilityDetailsModel> findByRequestId(UUID requestId);

    @Query(value = "SELECT * FROM lm_additional_facility_details WHERE lm_loan_id = :loanId LIMIT 1", nativeQuery = true)
    Optional<AdditionalFacilityDetailsModel> findByLoanIdOpt(@Param("loanId") UUID requestId);
}

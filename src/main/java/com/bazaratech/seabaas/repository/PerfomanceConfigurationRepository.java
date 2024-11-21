package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.model.PerformanceConfigurationModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.UUID;
import java.util.List;


@Repository
public interface PerfomanceConfigurationRepository extends JpaRepository<PerformanceConfigurationModel, UUID> {

        List<PerformanceConfigurationModel> findAll();

        @Query("from PerformanceConfigurationModel WHERE lm_startDpd <= ?1 AND  lm_endDpd >= ?1 AND lm_performanceClassification <> 'Overdraft'")
        PerformanceConfigurationModel findLoanPerformanceWhereStartDpdIsLessThanOrEqualAndEndDpdIsGreaterThanOrEqual(int dpd);

}

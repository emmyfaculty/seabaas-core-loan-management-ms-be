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

        @Query("from PerformanceConfigurationModel where lm_startDpd >= ?1 and lm_endDpd <= ?2")
        PerformanceConfigurationModel findWhereStartDpdIsGreaterThanEqualAndEndDpdIsLessThanEqual(int startDpd, int endDpd);

}

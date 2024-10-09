package com.bazaratech.seabaas.repository;

import com.bazaratech.seabaas.enums.InterestRateTypeEnum;
import com.bazaratech.seabaas.model.FloatingInterestDetailsModel;
import com.bazaratech.seabaas.model.InterestRateHistoryModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface InterestRateHistoryRepository extends JpaRepository<InterestRateHistoryModel, Long> {

    List<InterestRateHistoryModel> findByLoanIdOrderByCreatedTimeDesc(UUID loanId);
}

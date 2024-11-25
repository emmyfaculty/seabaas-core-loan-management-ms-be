package com.bazaratech.seabaas.repository.lms;

import com.bazaratech.seabaas.enums.InterestRateTypeEnum;
import com.bazaratech.seabaas.model.lms.FloatingInterestDetailsModel;
import com.bazaratech.seabaas.model.lms.InterestRateHistoryModel;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface InterestRateHistoryRepository extends JpaRepository<InterestRateHistoryModel, Long> {

    List<InterestRateHistoryModel> findByLoanIdOrderByCreatedTimeDesc(UUID loanId);
}

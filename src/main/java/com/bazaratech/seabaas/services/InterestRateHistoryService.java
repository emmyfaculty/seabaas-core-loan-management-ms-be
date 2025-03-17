package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.response.InterestRateHistoryResponseDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.lms.FloatingInterestDetailsModel;
import com.bazaratech.seabaas.model.lms.InterestRateHistoryModel;
import com.bazaratech.seabaas.repository.lms.FloatingInterestDetailsRepository;
import com.bazaratech.seabaas.repository.lms.InterestRateHistoryRepository;

import com.bazaratech.seabaas.util.LoggerUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class InterestRateHistoryService {

    private final InterestRateHistoryRepository interestRateHistoryRepository;
//    @Autowired
//    private LoggerUtil log;

    public InterestRateHistoryService(InterestRateHistoryRepository interestRateHistoryRepository) {
        this.interestRateHistoryRepository = interestRateHistoryRepository;
    }

    public List<InterestRateHistoryResponseDto> getLoanInterestRateHistory(UUID loanId) {


        List<InterestRateHistoryResponseDto> interestRateHistoryResponse = new ArrayList<>();
        List<InterestRateHistoryModel> interestRateHistory = interestRateHistoryRepository.findByLoanIdOrderByCreatedTimeDesc(loanId);

        if(!interestRateHistory.isEmpty()) {
            interestRateHistory.forEach(interestRate -> {
                InterestRateHistoryResponseDto intHistory = new InterestRateHistoryResponseDto();

                BeanUtils.copyProperties(interestRate, intHistory);

                interestRateHistoryResponse.add(intHistory);
            });
        }

        return interestRateHistoryResponse;
    }
}

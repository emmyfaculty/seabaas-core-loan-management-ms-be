package co.peerless.seabaas.services;

import co.peerless.seabaas.dto.response.InterestRateHistoryResponseDto;
import co.peerless.seabaas.model.lms.InterestRateHistoryModel;
import co.peerless.seabaas.repository.lms.InterestRateHistoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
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

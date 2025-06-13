package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanDto;
import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.request.LoanModificationRequest;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.model.lms.FloatingInterestDetailsModel;
import com.bazaratech.seabaas.repository.lms.FloatingInterestDetailsRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.repository.lms.LoanRequestRepository;

import com.bazaratech.seabaas.util.LoggerUtil;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.bazaratech.seabaas.util.CommonUtil.getCurrentUserToken;

/**
 * Service class responsible for managing floating interest rate calculations.
 * <p>
 * This service calculates, creates and updates floating interest rates.
 * </p>
 **/
@Service
@Slf4j
public class FloatingInterestService {
    private final FloatingInterestDetailsRepository floatingInterestDetailsRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepository loanRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final LoanService loanService;
    private final ModelMapper modelMapper;
    private final ExecutorService executorService;
//    @Autowired
//    private LoggerUtil log;

    public FloatingInterestService(FloatingInterestDetailsRepository floatingInterestDetailsRepository, LoanRequestRepository loanRequestRepository, LoanRepository loanRepository, LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, LoanRepaymentScheduleService loanRepaymentScheduleService, LoanService loanService, ModelMapper modelMapper) {
        this.floatingInterestDetailsRepository = floatingInterestDetailsRepository;
        this.loanRequestRepository = loanRequestRepository;
        this.loanRepository = loanRepository;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.loanService = loanService;
        this.modelMapper = modelMapper;
        this.executorService = Executors.newCachedThreadPool();
    }

    public ResponseBodyWrapperDto<ResponseStatusDto> createInterestRecord(Collection<FloatingInterestDetailsModel> request) {
        log.info("Received request to create interest records for {} items.", request.size());

        // Return response immediately
        ResponseStatusDto statusDto = new ResponseStatusDto();
        statusDto.setStatusDesc("0");
        statusDto.setStatusCode("Success");

        log.info("Responding immediately to the client.");
        ResponseBodyWrapperDto<ResponseStatusDto> response = new ResponseBodyWrapperDto<>(statusDto, null);

        // Process asynchronously
        executorService.submit(() -> processInterestRecords(request));

        return response;
    }


    @Async
    protected void processInterestRecords(Collection<FloatingInterestDetailsModel> request) {
        try {
            String token = getCurrentUserToken();

            for (FloatingInterestDetailsModel floating : request) {
                log.debug("Processing interest loans for interest type: {}", floating.getInterestType());

                Optional<FloatingInterestDetailsModel> existingRecords = floatingInterestDetailsRepository.findByInterestType(floating.getInterestType());
                if (existingRecords.isPresent()) {
                    log.info("Found existing records for interest type: {}.", floating.getInterestType());
                    for (FloatingInterestDetailsModel rate : request) {
                        FloatingInterestDetailsModel record = existingRecords.get();

                        record.setBaseInterestRate(rate.getBaseInterestRate());
                        updateInterestRates(record, token);
                        floatingInterestDetailsRepository.save(record);
                    }
                } else {
                    log.debug("No existing records found for interest type : {}", floating.getInterestType());
                    for (FloatingInterestDetailsModel interestRecord : request) {
                        updateInterestRates(interestRecord, token);
                    }
                    floatingInterestDetailsRepository.saveAll(request);
                }
            }
            log.info("Successfully saved {} interest records.", request.size());
        } catch (Exception e) {
            log.error("An error occurred during asynchronous processing: {}", e.getMessage(), e);
        }
    }

    protected void updateInterestRates(FloatingInterestDetailsModel record, String token) {
        try {
            log.info("Updating interest rates for interest type: {}", record.getInterestType());

            loanRequestRepository.findByInterestRateTypeAndRequestStatusAndStatusNotOrderByInterestRateTypeDesc(record.getInterestType(), RequestStatusEnum.ACTIVE, LoanStatus.CLOSED_REJECTED)
                    .forEach(request -> {
                        log.debug("Updating interest rate for loan request ID: {}", request.getRequestId());
                        request.setInterestRate(Optional.ofNullable(record.getBaseInterestRate()).orElse(BigDecimal.ZERO).add(Optional.ofNullable(request.getInterestRateSpread()).orElse(BigDecimal.ZERO)));
                        request.setBaseInterestRate(Optional.ofNullable(record.getBaseInterestRate()).orElse(BigDecimal.ZERO));

                        loanRequestRepository.save(request);
                    });

            loanRepository.findByInterestRateTypeAndRequestStatusOrderByInterestRateTypeDesc(record.getInterestType(), RequestStatusEnum.ACTIVE)
                    .forEach(loanRecord -> {
                        log.debug("Updating loan record ID: {}", loanRecord.getLoanId());

                        LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loanRecord, true);

                        loanRecord.setInterestRate(Optional.ofNullable(record.getBaseInterestRate()).orElse(BigDecimal.ZERO).add(Optional.ofNullable(loanRecord.getInterestRateSpread()).orElse(BigDecimal.ZERO)));
                        loanRecord.setPrincipal(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());
                        loanRecord.setBaseInterestRate(Optional.ofNullable(record.getBaseInterestRate()).orElse(BigDecimal.ZERO));
                        loanRepository.save(loanRecord);
                        log.debug("Generating repayment schedule for loan ID: {}", loanRecord.getLoanId());
                        LoanModificationRequest request = new LoanModificationRequest();
                        LoanDto loanDto = modelMapper.map(loanRecord, LoanDto.class);
                        request.setLoan(loanDto);
                        loanService.requestPerformingLoanModification(loanRecord.getLoanId(), request);
                    });

            floatingInterestDetailsRepository.save(record);
            log.info("Interest rates updated and record marked as processed for interest type: {}", record.getInterestType());
        }catch (Exception e){
            log.error("FloatingInterestService | updateInterestRates | Exception:{} ", e.getLocalizedMessage());
        }
    }
}

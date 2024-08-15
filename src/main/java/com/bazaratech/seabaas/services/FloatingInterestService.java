package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.response.ResponseBodyWrapperDto;
import com.bazaratech.seabaas.dto.response.ResponseStatusDto;
import com.bazaratech.seabaas.enums.InterestRateTypeEnum;
import com.bazaratech.seabaas.enums.LoanStatus;
import com.bazaratech.seabaas.enums.RequestStatusEnum;
import com.bazaratech.seabaas.exceptions.BadRequestException;
import com.bazaratech.seabaas.model.FloatingInterestDetailsModel;
import com.bazaratech.seabaas.repository.FloatingInterestDetailsRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.repository.LoanRequestRepository;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Optional;

import static com.bazaratech.seabaas.util.CommonUtil.getCurrentUserToken;

@Service
@Slf4j
public class FloatingInterestService {
    private final FloatingInterestDetailsRepository floatingInterestDetailsRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final LoanRepository loanRepository;
    private final LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator;
    private final LoanRepaymentScheduleService loanRepaymentScheduleService;

    public FloatingInterestService(FloatingInterestDetailsRepository floatingInterestDetailsRepository, LoanRequestRepository loanRequestRepository, LoanRepository loanRepository, LoanOutstandingBalanceCalculator loanOutstandingBalanceCalculator, LoanRepaymentScheduleService loanRepaymentScheduleService) {
        this.floatingInterestDetailsRepository = floatingInterestDetailsRepository;
        this.loanRequestRepository = loanRequestRepository;
        this.loanRepository = loanRepository;
        this.loanOutstandingBalanceCalculator = loanOutstandingBalanceCalculator;
        this.loanRepaymentScheduleService = loanRepaymentScheduleService;
    }

    @SneakyThrows
    public ResponseBodyWrapperDto<ResponseStatusDto> createInterestRecord(Collection<FloatingInterestDetailsModel> request) {
        try {
            log.info("Starting to create interest records for {} items.", request.size());

            String token = getCurrentUserToken();

            request.forEach(floating -> {
                log.debug("Processing interest loans for interest type: {}", floating.getInterestType());

                Collection<FloatingInterestDetailsModel> existingRecords = floatingInterestDetailsRepository.findByInterestType(floating.getInterestType());
                if (!existingRecords.isEmpty()) {
                    log.info("Found {} existing records for interest type: {}. Deleting them.", existingRecords.size(), floating.getInterestType());
                    existingRecords.forEach(record -> {
                        if(record.getInterestType().equals(InterestRateTypeEnum.FLOATING)) {
                            floatingInterestDetailsRepository.deleteById(record.getId());
                            log.debug("Deleted record with ID: {}", record.getId());
                        }
                    });
                } else {
                    log.debug("No existing records found for interest type : {}", floating.getInterestType());
                }

                request.forEach(interestRecord -> updateInterestRates(interestRecord, token));

                floatingInterestDetailsRepository.saveAll(request);
                log.info("Saved {} interest records.", request.size());
            });

            ResponseStatusDto statusDto = new ResponseStatusDto();
            statusDto.setStatusDesc("0");
            statusDto.setStatusCode("Success");

            log.info("Interest records created successfully.");
            return new ResponseBodyWrapperDto<>(statusDto, null);
        } catch (Exception e) {
            log.error("An error occurred while creating interest records: {}", e.getMessage(), e);
            throw new BadRequestException("An error occurred: " + e.getLocalizedMessage());
        }
    }

    private void updateInterestRates(FloatingInterestDetailsModel record, String token) {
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

                    LoanOutstandingBalanceDto loanOutstandingBalanceDto = loanOutstandingBalanceCalculator.calculate(loanRecord, token);

                    loanRecord.setInterestRate(Optional.ofNullable(record.getBaseInterestRate()).orElse(BigDecimal.ZERO) .add(Optional.ofNullable(loanRecord.getInterestRateSpread()).orElse(BigDecimal.ZERO)));
                    loanRecord.setPrincipal(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed());
                    loanRecord.setBaseInterestRate(Optional.ofNullable(record.getBaseInterestRate()).orElse(BigDecimal.ZERO));
                    loanRepository.save(loanRecord);
                    log.debug("Generating repayment schedule for loan ID: {}", loanRecord.getLoanId());
                    loanRepaymentScheduleService.generateLoanRepaymentSchedule(loanRecord.getLoanId(), false, false, false, false);
                });

        floatingInterestDetailsRepository.save(record);
        log.info("Interest rates updated and record marked as processed for interest type: {}", record.getInterestType());
    }
}

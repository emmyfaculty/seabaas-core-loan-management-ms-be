package com.bazaratech.seabaas.services;


import com.bazaratech.seabaas.dto.LoanRepaymentDTOData;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.model.cams.DailyOperatingBalances;
import com.bazaratech.seabaas.model.lms.EODAccrualRecordModel;
import com.bazaratech.seabaas.repository.cams.DailyOperatingBalanceRepository;
import com.bazaratech.seabaas.repository.lms.EODAccrualRecordRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;



@Slf4j
@Service
public class EODAccrualService {


    private static final String CACHE_KEY = "ALL_LOANS";
    private static  final String DEFAULT_CURRENCY = "NGN";
    private static  int totalNumberOfDays = 360;

    private final RedisTemplate<String, Object> redisTemplate;
    private final LoanRepository loanRepository;
    private final EODAccrualRecordRepository eodAccrualRecordRepository;
    private final DailyOperatingBalanceRepository dailyOperatingBalanceRepository;

    public EODAccrualService(RedisTemplate<String, Object> redisTemplate, LoanRepository loanRepository, EODAccrualRecordRepository eodAccrualRecordRepository, DailyOperatingBalanceRepository dailyOperatingBalanceRepository) {
        this.redisTemplate = redisTemplate;
        this.loanRepository = loanRepository;
        this.eodAccrualRecordRepository = eodAccrualRecordRepository;
        this.dailyOperatingBalanceRepository = dailyOperatingBalanceRepository;
    }


    @Async
    public void processEODAccrualInterest(List<EODRunTriggerDto> eodRequestDto) {
        int page = 0;
        int batchSize = 100;
        Page<Object[]> loanPage;

        try {
            do {
                Pageable pageable = PageRequest.of(page, batchSize);
                loanPage = loanRepository.fetchLoanAndRepaymentDetails(pageable);

                // Log the current page number
                log.info("Processing page number: {}", page + 1); // Logs page number in human-readable format (starting from 1)

                // Break the loop if there's no data
                if (loanPage == null || loanPage.isEmpty()) {
                    log.info("No more loan records to process. Exiting pagination loop.");
                }

                Map<String, List<LoanRepaymentDTOData>> loanDTOMap = loanPage.getContent().parallelStream()
                        .map(row -> new LoanRepaymentDTOData(
                                (String) row[0],
                                (row[1] != null) ? ((UUID) row[1]) : null,
                                (row[2] != null) ? ((BigDecimal) row[2]) : null,
                                (row[3] != null) ? ((String) row[3]) : null,
                                (row[4] != null) ? ((UUID) row[4]) : null,
                                (row[5] != null) ? ((Timestamp) row[5]) : null
                        ))
                        .collect(Collectors.groupingBy(LoanRepaymentDTOData::getLoanAccount));

                processLoans(eodRequestDto, loanDTOMap);
                page++;

                // Stop after processing the expected number of pages
                if (page >= 1184) { // Maximum expected pages
                    log.warn("Reached the maximum expected page count: {}. Stopping pagination to prevent infinite loop.", page);
                }

                // Stop the loop if we reach the last page
                if (!loanPage.hasNext()) {
                    log.info("No more pages available. Stopping pagination.");
                }

            } while (true);

        } catch (Exception ex) {
            log.error("Exception processing loan record accrual (processEODAccrualInterest) [Page {}]: {}", page, CommonUtil.getStackTraceAsString(ex, 100), ex);
        }
    }


    private void processLoans(List<EODRunTriggerDto> eodRequestDto, Map<String, List<LoanRepaymentDTOData>> loanPage) {
        try {
            loanPage.entrySet().parallelStream().forEach(entry -> {
                String accountNumber = entry.getKey(); // Account number as the key
                List<LoanRepaymentDTOData> loans = entry.getValue(); // List of loan data associated with the account
                log.info("processing account " + accountNumber);
                List<DailyOperatingBalances> accounts = dailyOperatingBalanceRepository.findAllByAccountNo(accountNumber);
                log.info("Size of daily operating balance " + accounts.size());
                if (accounts.isEmpty()) {
                    log.info("No record found for account: " + accountNumber);
                    return;
                }
                // Call toAccrualRecord once per account with the list of loans
                List<EODAccrualRecordModel> eodAccrualRecordModels = toAccrualRecord(eodRequestDto, loans, accountNumber, accounts);
                if (eodAccrualRecordModels != null && !eodAccrualRecordModels.isEmpty()) {
                    eodAccrualRecordRepository.saveAll(eodAccrualRecordModels);
                }
            });
        } catch (Exception ex) {
            log.error("Exception processing loan (processLoans): {}", CommonUtil.getStackTraceAsString(ex, 100), ex);
        }
    }


    private List<EODAccrualRecordModel> toFailedAccrualRecord(List<EODRunTriggerDto> eodRequestDto, LoanRepaymentDTOData loanModel) {
        try {
            List<EODAccrualRecordModel> eodAccrualRecordModels = new ArrayList<>();
                    EODAccrualRecordModel eodAccrualRecordModel = new EODAccrualRecordModel();
                    eodAccrualRecordModel.setLoanId(loanModel.getLoanId());
                    eodAccrualRecordModel.setRepaymentScheduleId(loanModel.getRescheduleId());
                    eodAccrualRecordModel.setAmount(BigDecimal.ZERO);
                    eodAccrualRecordModel.setAccrualDate(eodRequestDto.get(0).getCobDate());
                    eodAccrualRecordModel.setStatus(EODStatusEnum.Failed);
                    String successMessageLog =
                            String.format("Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f  | Days to Accrue: %s | Principal Amount: %.2f | Interest rate %.6f | repayment schedule %s",
                                    loanModel.getLoanAccount(), BigDecimal.ZERO, 1, BigDecimal.ZERO, loanModel.getInterestRate(), loanModel.getRescheduleId());
                    eodAccrualRecordModel.setDescription(successMessageLog);
                    eodAccrualRecordModels.add(eodAccrualRecordModel);
            return eodAccrualRecordModels;
        } catch (Exception ex) {
            String returnMessage = "Exception converting to  EODAccrualRecordModel (toAccrualRecord) , exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);
            log.error(returnMessage);
            return  null;
        }
    }


    private List<EODAccrualRecordModel> toAccrualRecord(List<EODRunTriggerDto> eodRequestDto, List<LoanRepaymentDTOData> loans, String account, List<DailyOperatingBalances> dailyOperatingBalances) {
        try {
            List<EODAccrualRecordModel> eodAccrualRecordModels = new ArrayList<>();

            for (DailyOperatingBalances dailyOperatingBalance : dailyOperatingBalances) {
                if (dailyOperatingBalance.getClosingBalance() != null && dailyOperatingBalance.getClosingBalance().compareTo(BigDecimal.ZERO) < 0) {

                    LoanRepaymentDTOData matchedLoan = loans.stream()
                            .filter(loan -> loan.getDueDate() != null)
                            .min(Comparator.comparing(loan -> {
                                LocalDateTime operatingBalanceCreatedAt = dailyOperatingBalance.getDateCreated().atStartOfDay(); // Converts to LocalDateTime (00:00:00)
                                LocalDateTime dueDateTime = loan.getDueDate().toLocalDateTime();
                                return Math.abs(ChronoUnit.SECONDS.between(dueDateTime, operatingBalanceCreatedAt));
                            }))
                            .orElse(null);

                    if (matchedLoan != null) {
                        EODAccrualRecordModel eodAccrualRecordModel = new EODAccrualRecordModel();
                        eodAccrualRecordModel.setLoanId(matchedLoan.getLoanId());
                        eodAccrualRecordModel.setRepaymentScheduleId(matchedLoan.getRescheduleId());

                        BigDecimal finalAccruedInterest = computeInterest(matchedLoan, dailyOperatingBalance.getClosingBalance(), 1, matchedLoan.getInterestRate());
                        eodAccrualRecordModel.setAmount(finalAccruedInterest);
                        eodAccrualRecordModel.setAccrualDate(dailyOperatingBalance.getDateCreated());
                        eodAccrualRecordModel.setStatus(EODStatusEnum.Successful);

                        String successMessageLog = String.format(
                                "Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f | Days to Accrue: %s | Principal Amount: %.2f | Interest rate %.6f | Repayment Schedule: %s",
                                account, finalAccruedInterest, 1, dailyOperatingBalance.getClosingBalance(), matchedLoan.getInterestRate(), matchedLoan.getRescheduleId()
                        );

                        eodAccrualRecordModel.setDescription(successMessageLog);
                        eodAccrualRecordModels.add(eodAccrualRecordModel);
                    }else {
                        EODAccrualRecordModel eodAccrualRecordModel = new EODAccrualRecordModel();
                        eodAccrualRecordModel.setLoanId(loans.get(0).getLoanId());
                        eodAccrualRecordModel.setRepaymentScheduleId(loans.get(0).getRescheduleId());

                        BigDecimal finalAccruedInterest = computeInterest(loans.get(0), dailyOperatingBalance.getClosingBalance(), 1, loans.get(0).getInterestRate());
                        eodAccrualRecordModel.setAmount(finalAccruedInterest);
                        eodAccrualRecordModel.setAccrualDate(dailyOperatingBalance.getDateCreated());
                        eodAccrualRecordModel.setStatus(EODStatusEnum.Successful);

                        String successMessageLog = String.format(
                                "Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f | Days to Accrue: %s | Principal Amount: %.2f | Interest rate %.6f | Repayment Schedule: %s",
                                account, finalAccruedInterest, 1, dailyOperatingBalance.getClosingBalance(), loans.get(0).getInterestRate(), loans.get(0).getRescheduleId()
                        );

                        eodAccrualRecordModel.setDescription(successMessageLog);
                        eodAccrualRecordModels.add(eodAccrualRecordModel);
                    }
                }
            }
            return eodAccrualRecordModels;
        } catch (Exception ex) {
            log.error("Exception converting to EODAccrualRecordModel (toAccrualRecord): {}", CommonUtil.getStackTraceAsString(ex, 100), ex);
            return null;
        }
    }


    public static BigDecimal computeInterest(LoanRepaymentDTOData loanModel, BigDecimal principal, int time, BigDecimal rate) {
        // Formula: (P * T * R) / (100 * 360)


        if(loanModel.getCurrency().equalsIgnoreCase(DEFAULT_CURRENCY)) {
            totalNumberOfDays = Year.isLeap(Year.now().getValue()) ? 366 : 365;
        }
        BigDecimal absolutePrincipal = principal.abs();

        BigDecimal denominator = new BigDecimal("100").multiply(new BigDecimal(totalNumberOfDays));
        BigDecimal timeBD = new BigDecimal(time);
        return absolutePrincipal.multiply(timeBD)
                .multiply(rate)
                .divide(denominator, 2, RoundingMode.HALF_UP);
    }
}

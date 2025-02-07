package com.bazaratech.seabaas.services;


import com.bazaratech.seabaas.dto.LoanRepaymentDTOData;
import com.bazaratech.seabaas.dto.request.EODRunTriggerDto;
import com.bazaratech.seabaas.enums.EODStatusEnum;
import com.bazaratech.seabaas.model.cams.DailyOperatingBalances;
import com.bazaratech.seabaas.model.lms.EODAccrualRecordModel;
import com.bazaratech.seabaas.model.lms.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.cams.DailyOperatingBalanceRepository;
import com.bazaratech.seabaas.repository.lms.EODAccrualRecordRepository;
import com.bazaratech.seabaas.repository.lms.LoanRepaymentScheduleRepository;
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
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;



@Slf4j
@Service
public class EODAccrualService {


    private static final String CACHE_KEY = "ALL_LOANS";
    private static  final String DEFAULT_CURRENCY = "NGN";
    private final RedisTemplate<String, Object> redisTemplate;
    private final LoanRepository loanRepository;
    private final EODAccrualRecordRepository eodAccrualRecordRepository;
    private final DailyOperatingBalanceRepository dailyOperatingBalanceRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;

    public EODAccrualService(RedisTemplate<String, Object> redisTemplate, LoanRepository loanRepository, EODAccrualRecordRepository eodAccrualRecordRepository, DailyOperatingBalanceRepository dailyOperatingBalanceRepository, LoanRepaymentScheduleRepository loanRepaymentScheduleRepository) {
        this.redisTemplate = redisTemplate;
        this.loanRepository = loanRepository;
        this.eodAccrualRecordRepository = eodAccrualRecordRepository;
        this.dailyOperatingBalanceRepository = dailyOperatingBalanceRepository;
        this.loanRepaymentScheduleRepository = loanRepaymentScheduleRepository;
    }


    @Async
    public CompletableFuture<Void> processEODAccrualInterest(List<EODRunTriggerDto> eodRequestDto) {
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
                    break;
                }
                List<LoanRepaymentDTOData> loanDTOList = loanPage.getContent().parallelStream()
                        .map(row -> new LoanRepaymentDTOData(
                                (String) row[0],
                                (row[1] != null) ? ((UUID) row[1]) : null,
                                (row[2] != null) ? ((BigDecimal) row[2]) : null,
                                (row[3] != null) ? ((String) row[3]) : null
                        ))
                        .collect(Collectors.toList());

                processLoans(eodRequestDto, loanDTOList);
                page++;

                // Stop after processing the expected number of pages


                // Stop the loop if we reach the last page
                if (!loanPage.hasNext()) {
                    log.info("No more pages available. Stopping pagination.");
                    break;
                }

            } while (true);

        } catch (Exception ex) {
            log.error("Exception processing loan record accrual (processEODAccrualInterest) [Page {}]: {}", page, CommonUtil.getStackTraceAsString(ex, 100));
        }
        return CompletableFuture.completedFuture(null);
    }


    private void processLoans(List<EODRunTriggerDto> eodRequestDto, List<LoanRepaymentDTOData> loanPage) {
        try {
            // Group loans by account number dynamically

            loanPage.parallelStream().forEach(loan -> {

                log.info("Processing account: {}", loan.getLoanAccount());

                List<DailyOperatingBalances> accounts = dailyOperatingBalanceRepository.findAllByAccountNo(loan.getLoanAccount());
                log.info("Size of daily operating balance for {}: {}", loan.getLoanAccount(), accounts.size());

                if (accounts.isEmpty()) {
                    log.info("No record found for account: {}", loan.getLoanAccount());
                    return;
                }

                // Call toAccrualRecord once per account with the list of loans
                List<EODAccrualRecordModel> eodAccrualRecordModels = toAccrualRecord(eodRequestDto, loan, accounts);
                if (eodAccrualRecordModels != null && !eodAccrualRecordModels.isEmpty()) {
                    eodAccrualRecordRepository.saveAll(eodAccrualRecordModels);
                }
            });
        } catch (Exception ex) {
            log.error("Exception processing loan (processLoans): {}", CommonUtil.getStackTraceAsString(ex, 100));
        }
    }



    private List<EODAccrualRecordModel> toAccrualRecord(List<EODRunTriggerDto> eodRequestDto, LoanRepaymentDTOData loan, List<DailyOperatingBalances> dailyOperatingBalances) {
        try {
            List<EODAccrualRecordModel> eodAccrualRecordModels = new ArrayList<>();
            String account = loan.getLoanAccount(); // Define account from loan

            // Fetch all repayment schedules for the given loan
            List<LoanRepaymentScheduleModel> loanRepaymentScheduleModels = loanRepaymentScheduleRepository.findByLoanId(loan.getLoanId());

            for (DailyOperatingBalances dailyOperatingBalance : dailyOperatingBalances) {
                if (dailyOperatingBalance.getClosingBalance() != null && dailyOperatingBalance.getClosingBalance().compareTo(BigDecimal.ZERO) < 0) {

                    // Find the closest due date for this operating balance
                    LoanRepaymentScheduleModel matchedSchedule = loanRepaymentScheduleModels.stream()
                            .filter(schedule -> schedule.getDueDate() != null)
                            .min(Comparator.comparing(schedule -> {
                                LocalDate balanceDate = dailyOperatingBalance.getDateCreated();
                                LocalDate scheduleDueDate = schedule.getDueDate();
                                return Math.abs(ChronoUnit.DAYS.between(scheduleDueDate, balanceDate)); // Compare based on days difference
                            }))
                            .orElse(null);
                    EODAccrualRecordModel eodAccrualRecordModel = new EODAccrualRecordModel();
                    eodAccrualRecordModel.setLoanId(loan.getLoanId());
                    eodAccrualRecordModel.setRepaymentScheduleId((matchedSchedule != null) ? matchedSchedule.getId() : null);
                    BigDecimal finalAccruedInterest = computeInterest(loan, dailyOperatingBalance.getClosingBalance(), 1, loan.getInterestRate());
                    eodAccrualRecordModel.setAmount(finalAccruedInterest);
                    eodAccrualRecordModel.setAccrualDate(dailyOperatingBalance.getDateCreated());
                    eodAccrualRecordModel.setStatus(EODStatusEnum.Successful);

                    // Logging for successful accrual
                    String successMessageLog = String.format(
                            "EOD Interest Accrual Service | Accrual processed | Loan ID: %s | Interest Accrued: %.2f | Days to Accrue: %d | Principal Amount: %.2f | Interest Rate: %.6f | Repayment Schedule: %s",
                            account, finalAccruedInterest, 1, dailyOperatingBalance.getClosingBalance(),
                            loan.getInterestRate(), (matchedSchedule != null) ? matchedSchedule.getId() : "N/A"
                    );

                    eodAccrualRecordModel.setDescription(successMessageLog);
                    eodAccrualRecordModels.add(eodAccrualRecordModel);
                }
            }
            return eodAccrualRecordModels;
        } catch (Exception ex) {
            log.error("Exception converting to EODAccrualRecordModel (toAccrualRecord): {}", CommonUtil.getStackTraceAsString(ex, 100));
            return Collections.emptyList(); // Return an empty list instead of null to avoid NullPointerExceptions
        }
    }


    public static BigDecimal computeInterest(LoanRepaymentDTOData loanModel, BigDecimal principal, int time, BigDecimal rate) {
        // Formula: (P * T * R) / (100 * 360)

        int localTotalNumberOfDays = loanModel.getCurrency().equalsIgnoreCase(DEFAULT_CURRENCY)
                ? (Year.isLeap(Year.now().getValue()) ? 366 : 365)
                : 360;
        BigDecimal absolutePrincipal = principal.abs();

        BigDecimal denominator = new BigDecimal("100").multiply(new BigDecimal(localTotalNumberOfDays));
        BigDecimal timeBD = new BigDecimal(time);
        return absolutePrincipal.multiply(timeBD)
                .multiply(rate)
                .divide(denominator, 2, RoundingMode.HALF_UP);
    }
}

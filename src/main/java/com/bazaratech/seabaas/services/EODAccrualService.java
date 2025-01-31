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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;



@Slf4j
@Service
public class EODAccrualService {


    private static final String CACHE_KEY = "ALL_LOANS";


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


            List<LoanRepaymentDTOData> allLoans = new ArrayList<>();

            do {
                Pageable pageable = PageRequest.of(page, batchSize);
                loanPage = loanRepository.fetchLoanAndRepaymentDetails(pageable);

                List<LoanRepaymentDTOData> loanDTOs = loanPage.getContent().parallelStream()
                        .map(row -> new LoanRepaymentDTOData(
                                (String) row[0],
                                (row[1] != null) ? ((UUID) row[1]) : null,
                                (row[2] != null) ? ((BigDecimal) row[2]) : null,
                                (row[3] != null) ? ((UUID) row[3]) : null

                        ))
                        .collect(Collectors.toList());

                processLoans(loanDTOs);
                page++;

            } while (loanPage.hasNext());


        } catch (Exception ex) {
            ex.printStackTrace();
            String returnMessage = "Exception processing loan record accrual (processEODAccrualInterest) [" + page + "], exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);
            log.error(returnMessage);

        }
    }


    private void processLoans(List<LoanRepaymentDTOData> loanPage) {

        try {
            loanPage.parallelStream().forEach(loan -> {
                List<DailyOperatingBalances> accounts = dailyOperatingBalanceRepository.findAllByAccountNo(loan.getLoanAccount());
                if (accounts.isEmpty()) {
                    return;
                }

                List<EODAccrualRecordModel> eodAccrualRecordModels = toAccrualRecord(loan, accounts);
                eodAccrualRecordRepository.saveAll(eodAccrualRecordModels);
            });
        }catch (Exception ex) {
            ex.printStackTrace();
            String returnMessage = "Exception processing loan (processLoans) , exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);
            log.error(returnMessage);
        }
    }

    private List<EODAccrualRecordModel> toAccrualRecord(LoanRepaymentDTOData loanModel, List<DailyOperatingBalances> dailyOperatingBalances) {
        try {
            List<EODAccrualRecordModel> eodAccrualRecordModels = new ArrayList<>();
            for (DailyOperatingBalances dailyOperatingBalance : dailyOperatingBalances) {

                if (dailyOperatingBalance.getClosingBalance() != null) {
                    EODAccrualRecordModel eodAccrualRecordModel = new EODAccrualRecordModel();
                    eodAccrualRecordModel.setLoanId(loanModel.getLoanId());
                    eodAccrualRecordModel.setRepaymentScheduleId(loanModel.getRescheduleId());
                    BigDecimal finalAccruedInterest = computeInterest(dailyOperatingBalance.getClosingBalance(), 1, loanModel.getInterestRate());
                    eodAccrualRecordModel.setAmount(finalAccruedInterest);
                    eodAccrualRecordModel.setStatus(EODStatusEnum.Successful);
                    String successMessageLog =
                            String.format("Eod Interest Accrual Service | accrual processed | Loan ID: %s | Interest Accrued: %.2f  | Days to Accrue: %s | Principal Amount: %.2f | Interest rate %.6f | repayment schedule %s",
                                    loanModel.getLoanAccount(), finalAccruedInterest, 1, dailyOperatingBalance.getClosingBalance(), loanModel.getInterestRate(), loanModel.getRescheduleId());
                    eodAccrualRecordModel.setDescription(successMessageLog);
                    eodAccrualRecordModels.add(eodAccrualRecordModel);
                }
            }
            return eodAccrualRecordModels;
        } catch (Exception ex) {
            String returnMessage = "Exception converting to  EODAccrualRecordModel (toAccrualRecord) , exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);
            log.error(returnMessage);
            return  null;
        }
    }


    public static BigDecimal computeInterest(BigDecimal principal, int time, BigDecimal rate) {
        // Formula: (P * T * R) / (100 * 360)
        BigDecimal denominator = new BigDecimal("100").multiply(new BigDecimal("360"));
        BigDecimal timeBD = new BigDecimal(time);
        return principal.multiply(timeBD)
                .multiply(rate)
                .divide(denominator, 2, RoundingMode.HALF_UP);
    }
}

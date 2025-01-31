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
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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


            List<LoanRepaymentDTOData> allLoans = new ArrayList<>();

            do {
                Pageable pageable = PageRequest.of(page, batchSize);
                loanPage = loanRepository.fetchLoanAndRepaymentDetails(pageable);
                List<LoanRepaymentDTOData> loanDTOs = loanPage.getContent().parallelStream()
                        .map(row -> new LoanRepaymentDTOData(
                                (String) row[0],
                                (row[1] != null) ? ((UUID) row[1]) : null,
                                (row[2] != null) ? ((BigDecimal) row[2]) : null,
                                (row[3] != null) ? ((String) row[3]) : null,
                                (row[4] != null) ? ((UUID) row[4]) : null


                        ))
                        .collect(Collectors.toList());

                processLoans(eodRequestDto, loanDTOs);
                page++;

            } while (loanPage.hasNext());


        } catch (Exception ex) {
            ex.printStackTrace();
            String returnMessage = "Exception processing loan record accrual (processEODAccrualInterest) [" + page + "], exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);
            log.error(returnMessage);

        }
    }


    private void processLoans(List<EODRunTriggerDto> eodRequestDto,  List<LoanRepaymentDTOData> loanPage) {

        try {
            loanPage.parallelStream().forEach(loan -> {
                List<DailyOperatingBalances> accounts = dailyOperatingBalanceRepository.findAllByAccountNo(loan.getLoanAccount());
                if (accounts.isEmpty()) {
//                    toFailedAccrualRecord(eodRequestDto, loan);
                    return;
                }
                List<EODAccrualRecordModel> eodAccrualRecordModels = toAccrualRecord(eodRequestDto, loan, accounts);
                eodAccrualRecordRepository.saveAll(eodAccrualRecordModels);
            });
        }catch (Exception ex) {
            ex.printStackTrace();
            String returnMessage = "Exception processing loan (processLoans) , exception thrown" + CommonUtil.getStackTraceAsString(ex, 100);
            log.error(returnMessage);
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


    private List<EODAccrualRecordModel> toAccrualRecord(List<EODRunTriggerDto> eodRequestDto,LoanRepaymentDTOData loanModel, List<DailyOperatingBalances> dailyOperatingBalances) {
        try {
            List<EODAccrualRecordModel> eodAccrualRecordModels = new ArrayList<>();
            for (DailyOperatingBalances dailyOperatingBalance : dailyOperatingBalances) {
                if (dailyOperatingBalance.getClosingBalance() != null && dailyOperatingBalance.getClosingBalance().compareTo(BigDecimal.ZERO) < 0) {
                    EODAccrualRecordModel eodAccrualRecordModel = new EODAccrualRecordModel();
                    eodAccrualRecordModel.setLoanId(loanModel.getLoanId());
                    eodAccrualRecordModel.setRepaymentScheduleId(loanModel.getRescheduleId());
                    BigDecimal finalAccruedInterest = computeInterest(loanModel , dailyOperatingBalance.getClosingBalance(), 1, loanModel.getInterestRate());
                    eodAccrualRecordModel.setAmount(finalAccruedInterest);
                    eodAccrualRecordModel.setAccrualDate(dailyOperatingBalance.getDateCreated());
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

package co.peerless.seabaas.services;

import co.peerless.seabaas.dto.LoanOutstandingBalanceDto;
import co.peerless.seabaas.dto.LoanRepaymentDto;
import co.peerless.seabaas.dto.OutstandingBalPaidPerScheduleDto;
import co.peerless.seabaas.dto.response.ChargeResponseBodyDto;
import co.peerless.seabaas.dto.response.EocDateChangeResponse;
import co.peerless.seabaas.dto.response.TaxResponseBodyDto;
import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.model.lms.LoanModel;
import co.peerless.seabaas.model.lms.LoanRepaymentScheduleModel;
import co.peerless.seabaas.repository.lms.LoanRepaymentScheduleRepository;
import co.peerless.seabaas.util.CommonUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;

import static co.peerless.seabaas.util.CommonUtil.getRemainingTenorInDays;
import static co.peerless.seabaas.util.CommonUtil.roundBigDecimalAmount;

/**
 * Service class responsible for calculating the outstanding balance of a loan.
 * <p>
 * This service is designed to calculate the remaining balance on a loan, taking into account
 * factors such as the original loan amount, repayments made, interest accrued, and any fees
 * or penalties.
 * </p>
 **/
@Service
@Slf4j
@RequiredArgsConstructor
public class LoanOutstandingBalanceCalculator {
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final CommonUtil commonUtil;
    private final CamsService camsService;
//    @Autowired
//    private LoggerUtil log;


    public LoanOutstandingBalanceDto calculate(LoanModel loan, boolean shouldGetPrincipalBal) {

        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanIdOrderByDueDateAsc(loan.getLoanId());

        List<OutstandingBalPaidPerScheduleDto> balPaidPerScheduleList = new ArrayList<>();
        LocalDate lastDueDate = null;

        if (!loanRepaymentSchedule.isEmpty()) {
            lastDueDate = loanRepaymentSchedule.get(0).getDueDate();
        }

        HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap = new HashMap<>();
        HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap = new HashMap<>();

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = new LoanOutstandingBalanceDto();
        BigDecimal totalOutstandingAmountOwed = BigDecimal.ZERO;

        BigDecimal totalInterestOwed = BigDecimal.ZERO;
        BigDecimal totalInterestAccrued = BigDecimal.ZERO;
        BigDecimal totalPrincipalPaid = BigDecimal.ZERO;
        BigDecimal totalFullTermInterest = BigDecimal.ZERO;
        BigDecimal totalInterestPaid = BigDecimal.ZERO;
        BigDecimal totalPenaltyCharged = BigDecimal.ZERO;
        BigDecimal totalPenaltyPaid = BigDecimal.ZERO;
        BigDecimal pastDueObligationAmount = BigDecimal.ZERO;
        LocalDate nextScheduledRepayment = null;

        boolean seenTheNextScheduledRepayment = false;
        int remainingRepaymentPeriods = 0;

        BigDecimal totalOutstandingPenalty = BigDecimal.ZERO;

        for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedule) {

            totalFullTermInterest = totalFullTermInterest.add(schedule.getInterest() == null ? BigDecimal.ZERO : schedule.getInterest());
            totalPenaltyCharged = totalPenaltyCharged.add(schedule.getPenalty() == null ? BigDecimal.ZERO : schedule.getPenalty());

            //Calculate the sum of all the paid obligations
            totalPrincipalPaid = totalPrincipalPaid.add(schedule.getPrincipalPaid() == null ? BigDecimal.ZERO : schedule.getPrincipalPaid());
            totalInterestPaid = totalInterestPaid.add(schedule.getInterestPaid() == null ? BigDecimal.ZERO : schedule.getInterestPaid());
            totalPenaltyPaid = totalPenaltyPaid.add(schedule.getPenaltyPaid() == null ? BigDecimal.ZERO : schedule.getPenaltyPaid());


            if (schedule.getPaymentStatus() == null || !schedule.getPaymentStatus().equals(LoanRepaymentStatus.PAID)) {

                //Fetch next schedule repayment date
                if (!seenTheNextScheduledRepayment) {
                    nextScheduledRepayment = schedule.getDueDate().isAfter(LocalDate.now())
                            ? schedule.getDueDate() : null;
                    if (nextScheduledRepayment != null) {
                        seenTheNextScheduledRepayment = true;
                    }
                }

                if (!isScheduleExpired(schedule) && (
                                        schedule.getPaymentStatus() == null ||
                                                schedule.getLoanStatus() == null ||
                                                LoanRepaymentStatus.NOT_DUE.equals(schedule.getPaymentStatus()) ||
                                                LoanRepaymentStatus.NOT_DUE.equals(schedule.getLoanStatus())
                )) {
                    remainingRepaymentPeriods++;
                }

                if (schedule.getDueDate() != null && schedule.getDueDate().isBefore(LocalDate.now())
                        && (lastDueDate == null || schedule.getDueDate().isAfter(lastDueDate))) {
                    lastDueDate = schedule.getDueDate();
                }

                BigDecimal interestOwedPerSchedule = schedule.getInterest();
                BigDecimal principalOwedPerSchedule = schedule.getPrincipal();
                BigDecimal interestAccruedPerSchedule = schedule.getInterestAccrued() == null ? BigDecimal.ZERO
                        : schedule.getInterestAccrued();

                BigDecimal outstandingPenaltyPerSchedule = BigDecimal.ZERO;


                LoanRepaymentStatus status = schedule.getPaymentStatus();
                if (
                        isScheduleExpired(schedule) ||
                                (
                                        status != null &&
                                                EnumSet.of(
                                                        LoanRepaymentStatus.LATE,
                                                        LoanRepaymentStatus.GRACE,
                                                        LoanRepaymentStatus.PAST_DUE,
                                                        LoanRepaymentStatus.DUE,
                                                        LoanRepaymentStatus.PARTIALLY_PAID
                                                ).contains(status)
                                )
                ) {

                    interestOwedPerSchedule = schedule.getInterest().subtract(schedule.getInterestPaid() == null ?
                            BigDecimal.ZERO : schedule.getInterestPaid());

                    principalOwedPerSchedule = schedule.getPrincipal().subtract(schedule.getPrincipalPaid() == null ?
                            BigDecimal.ZERO : schedule.getPrincipalPaid());

                    outstandingPenaltyPerSchedule = (schedule.getPenalty() == null ? BigDecimal.ZERO : schedule.getPenalty())
                            .subtract(schedule.getPenaltyPaid() == null || schedule.getPenaltyPaid().compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : schedule.getPenaltyPaid());
                    totalOutstandingPenalty = totalOutstandingPenalty.add(outstandingPenaltyPerSchedule);


                    interestAccruedPerSchedule = interestOwedPerSchedule;

                    //Calculate total past due obligations
                    pastDueObligationAmount = pastDueObligationAmount.add(interestOwedPerSchedule)
                            .add(principalOwedPerSchedule).add(outstandingPenaltyPerSchedule);
                }

                totalInterestAccrued = totalInterestAccrued.add(interestAccruedPerSchedule);
                totalInterestOwed = totalInterestOwed.add(interestOwedPerSchedule);

                OutstandingBalPaidPerScheduleDto balPaidPerScheduleDto = new OutstandingBalPaidPerScheduleDto();
                balPaidPerScheduleDto.setScheduleId(schedule.getId());
                balPaidPerScheduleDto.setPaymentStatus(LoanRepaymentStatus.PAID);
                balPaidPerScheduleDto.setPenaltyPaid(roundBigDecimalAmount(outstandingPenaltyPerSchedule));
                balPaidPerScheduleDto.setInterestPaid(roundBigDecimalAmount(interestAccruedPerSchedule));
                balPaidPerScheduleDto.setPrincipalPaid(roundBigDecimalAmount(principalOwedPerSchedule));
                balPaidPerScheduleDto.setTotalAmountPaid(roundBigDecimalAmount(principalOwedPerSchedule.add(interestAccruedPerSchedule)));
                balPaidPerScheduleList.add(balPaidPerScheduleDto);


            } else {
                if (schedule.getDueDate() != null && lastDueDate != null && schedule.getDueDate().isAfter(lastDueDate)) {
                    lastDueDate = schedule.getDueDate();
                }
            }
        }

        BigDecimal totalPrincipalOwed = BigDecimal.ZERO;

        if (shouldGetPrincipalBal) {
            totalPrincipalOwed = commonUtil.getPrincipalBalance(loan.getLoanAccount());
        }


        // API contract: show "principal owed" as a positive number only when the ledger balance is negative.
        // If principal is positive (credit), expose 0 instead of the positive amount.
        totalPrincipalOwed = totalPrincipalOwed.compareTo(BigDecimal.ZERO) < 0
                ? totalPrincipalOwed.abs()
                : BigDecimal.ZERO;

        totalOutstandingAmountOwed = totalInterestAccrued.add(totalPrincipalOwed).add(totalOutstandingPenalty);


        loanOutstandingBalanceDto.setTotalOutstandingAmountOwed(roundBigDecimalAmount(totalOutstandingAmountOwed));
        loanOutstandingBalanceDto.setTotalOutstandingPenalty(roundBigDecimalAmount(totalOutstandingPenalty));
        loanOutstandingBalanceDto.setTotalInterestAccrued(roundBigDecimalAmount(totalInterestAccrued));
        loanOutstandingBalanceDto.setTotalPrincipalOwed(roundBigDecimalAmount(totalPrincipalOwed));
        loanOutstandingBalanceDto.setChargeResponseCacheMap(chargeResponseCacheMap);
        loanOutstandingBalanceDto.setTaxResponsesCacheMap(taxResponsesCacheMap);
        loanOutstandingBalanceDto.setLoanRepaymentSchedule(loanRepaymentSchedule);
        loanOutstandingBalanceDto.setTotalInterestOwed(roundBigDecimalAmount(totalInterestOwed));
        loanOutstandingBalanceDto.setBalPaidPerScheduleDtoList(balPaidPerScheduleList);
        loanOutstandingBalanceDto.setTotalPrincipalPaid(totalPrincipalPaid);
        loanOutstandingBalanceDto.setTotalInterestPaid(totalInterestPaid);
        loanOutstandingBalanceDto.setTotalPenaltyCharged(totalPenaltyCharged);
        loanOutstandingBalanceDto.setTotalPenaltyPaid(totalPenaltyPaid);
        loanOutstandingBalanceDto.setTotalFullTermInterest(totalFullTermInterest);
        loanOutstandingBalanceDto.setMoratoriumExpiryDate(loan.getMoratoriumExpiryDate());
        loanOutstandingBalanceDto.setMoratoriumPeriodActive(isMoratoriumActive(loan));
        loanOutstandingBalanceDto.setNextRepaymentDate(nextScheduledRepayment);
        loanOutstandingBalanceDto.setPastDueObligationAmount(pastDueObligationAmount);
        loanOutstandingBalanceDto.setRemainingRepaymentPeriods(remainingRepaymentPeriods);
        loanOutstandingBalanceDto.setRemainingTenorCountInDays((int) getRemainingTenorInDays(loan, loanRepaymentSchedule));
        loanOutstandingBalanceDto.setLastDueDate(lastDueDate);
        return loanOutstandingBalanceDto;
    }


    public LoanRepaymentDto formulateLoanRepaymentsDto(LoanModel loanModel) {

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = calculate(loanModel, true);

        return LoanRepaymentDto.builder()
                .totalPrinciple(loanModel.getPrincipal())
                .loanAccount(loanModel.getLoanAccount())
                .totalPrincipleBalance(loanOutstandingBalanceDto.getTotalPrincipalOwed())
                .totalPrinciplePaid(loanOutstandingBalanceDto.getTotalPrincipalPaid())
                .totalInterest(loanOutstandingBalanceDto.getTotalFullTermInterest())
                .totalInterestPaid(loanOutstandingBalanceDto.getTotalInterestPaid())
                .totalInterestBalance(loanOutstandingBalanceDto.getTotalInterestAccrued())
                .totalPenalty(loanOutstandingBalanceDto.getTotalPenaltyCharged())
                .totalPenaltyPaid(loanOutstandingBalanceDto.getTotalPenaltyPaid())
                .totalPenaltyBalance(loanOutstandingBalanceDto.getTotalOutstandingPenalty())
                .moratoriumExpiryDate(loanModel.getMoratoriumExpiryDate())
                .isMoratoriumPeriodActive(loanOutstandingBalanceDto.isMoratoriumPeriodActive())
                .nextRepaymentDate(loanOutstandingBalanceDto.getNextRepaymentDate())
                .pastDueObligationAmt(loanOutstandingBalanceDto.getPastDueObligationAmount())
                .totalOutstandingAmt(loanOutstandingBalanceDto.getTotalOutstandingAmountOwed())
                .OutstandingPrincipal(loanOutstandingBalanceDto.getTotalPrincipalOwed())
                .outstandingTenor(loanOutstandingBalanceDto.getRemainingTenorCountInDays())
                .build();
    }

    private boolean isMoratoriumActive(LoanModel loanModel) {
        return loanModel.getIsMoratoriumReq() && loanModel.getMoratoriumExpiryDate() != null
                && loanModel.getMoratoriumExpiryDate().isAfter(LocalDate.now());
    }

    private boolean isScheduleExpired(LoanRepaymentScheduleModel schedule) {

//        return LocalDate.now().isAfter(schedule.getDueDate());

        // change to use business date
        EocDateChangeResponse.Value businessData = camsService.eocDate();
        if (businessData == null || businessData.getDate() == null) {
            log.error("Error retrieving business date (isScheduleExpired) ");
        }
        LocalDate businessDate = LocalDate.parse(businessData.getDate());
        return businessDate.isAfter(schedule.getDueDate());
    }

}

package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.account.retriever.AccountRetrieverClient;
import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
import com.bazaratech.seabaas.dto.LoanRepaymentDto;
import com.bazaratech.seabaas.dto.OutstandingBalPaidPerScheduleDto;
import com.bazaratech.seabaas.dto.ProductResponseDto;
import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.dto.response.ProductChargeAndTaxResponseBodyDto;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.enums.ChargeAndTaxApplicableType;
import com.bazaratech.seabaas.enums.LoanRepaymentStatus;
import com.bazaratech.seabaas.model.LoanModel;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.bazaratech.seabaas.repository.LoanRepaymentScheduleRepository;
import com.bazaratech.seabaas.repository.LoanRepository;
import com.bazaratech.seabaas.util.CommonUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static com.bazaratech.seabaas.util.CommonUtil.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class LoanOutstandingBalanceCalculator {
    private final RetrieveProductCreditFactoryDetails productDetails;
    private final TaxDetailRetriever taxDetailRetriever;
    private final LoanDisbursementService loanDisbursementService;
    private final ChargeDetailRetriever chargeDetailsRetriever;
    private final LoanRepository loanRepository;
    private final LoanRepaymentScheduleRepository loanRepaymentScheduleRepository;
    private final AccountRetrieverClient accountRetrieverClient;
    public static final String POSTED_TAX_AMOUNT = "tax";
    public static final String POSTED_CHARGE_AMOUNT = "charge";



    public LoanOutstandingBalanceDto calculate(LoanModel loan, String token) {

        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanIdOrderByDueDateAsc(loan.getLoanId());

        List<OutstandingBalPaidPerScheduleDto> balPaidPerScheduleList = new ArrayList<>();
        LocalDateTime lastDueDateTime = null;

        if (!loanRepaymentSchedule.isEmpty()) {
            lastDueDateTime = loanRepaymentSchedule.get(0).getDueDate();
        }

        HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap = new HashMap<>();
        HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap = new HashMap<>();

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = new LoanOutstandingBalanceDto();
        BigDecimal totalOutstandingAmountOwed = BigDecimal.ZERO;

        BigDecimal totalInterestOwed =  BigDecimal.ZERO;
        BigDecimal totalInterestAccrued =  BigDecimal.ZERO;
        BigDecimal totalPrincipalPaid =  BigDecimal.ZERO;
        BigDecimal totalFullTermInterest =  BigDecimal.ZERO;
        BigDecimal totalInterestPaid =  BigDecimal.ZERO;
        BigDecimal totalPenaltyCharged =  BigDecimal.ZERO;
        BigDecimal totalPenaltyPaid =  BigDecimal.ZERO;
        BigDecimal pastDueObligationAmount =  BigDecimal.ZERO;
        LocalDateTime nextScheduledRepayment = null;

        boolean seenTheNextScheduledRepayment = false;
        int remainingRepaymentPeriods = 0;

        BigDecimal totalOutstandingPenalty =  BigDecimal.ZERO;

        for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedule) {

            totalFullTermInterest = totalFullTermInterest.add(schedule.getInterest() == null ? BigDecimal.ZERO : schedule.getInterest());
            totalPenaltyCharged = totalPenaltyCharged.add(schedule.getPenalty() == null ? BigDecimal.ZERO : schedule.getPenalty());

            //Calculate the sum of all the paid obligations
            totalPrincipalPaid = totalPrincipalPaid.add(schedule.getPrincipalPaid() == null ? BigDecimal.ZERO : schedule.getPrincipalPaid());
            totalInterestPaid = totalInterestPaid.add(schedule.getInterestPaid() == null ? BigDecimal.ZERO : schedule.getInterestPaid());
            totalPenaltyPaid = totalPenaltyPaid.add(schedule.getPenaltyPaid() == null ? BigDecimal.ZERO : schedule.getPenaltyPaid());

            if (!schedule.getPaymentStatus().equals(LoanRepaymentStatus.PAID)) {

                //Fetch next schedule repayment date
                if (!seenTheNextScheduledRepayment) {
                    nextScheduledRepayment = schedule.getDueDate().isAfter(LocalDateTime.now())
                            ? schedule.getDueDate() : null;
                    if (nextScheduledRepayment != null) {
                        seenTheNextScheduledRepayment = true;
                    }
                }

                if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.NOT_DUE)) {
                    remainingRepaymentPeriods++;
                } else {
                    if (schedule.getDueDate() != null && lastDueDateTime != null && schedule.getDueDate().isAfter(lastDueDateTime)) {
                        lastDueDateTime = schedule.getDueDate();
                    }
                    if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.DUE)) {
                        loanOutstandingBalanceDto.setAScheduledRepaymentDue(true);
                    } else if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.LATE)) {
                        loanOutstandingBalanceDto.setAScheduledRepaymentLate(true);
                    }
                }

                BigDecimal interestOwedPerSchedule = schedule.getInterest();
                BigDecimal principalOwedPerSchedule = schedule.getPrincipal();

                BigDecimal interestAccruedPerSchedule = schedule.getInterestAccrued() == null ? BigDecimal.ZERO
                        : schedule.getInterestAccrued();

                BigDecimal outstandingPenaltyPerSchedule;

                if (LoanRepaymentStatus.PARTIALLY_PAID.equals(schedule.getPaymentStatus())) {
                    interestOwedPerSchedule = schedule.getInterest().subtract(schedule.getInterestPaid() == null ? BigDecimal.ZERO : schedule.getInterestPaid());
                    principalOwedPerSchedule = schedule.getPrincipal().subtract(schedule.getPrincipalPaid() == null ? BigDecimal.ZERO : schedule.getPrincipalPaid());
                    BigDecimal interestAccrued = schedule.getInterestAccrued() == null ? BigDecimal.ZERO : schedule.getInterestAccrued();
                    BigDecimal interestPaid = schedule.getInterestPaid() == null ? BigDecimal.ZERO : schedule.getInterestPaid();
                    interestAccruedPerSchedule = interestAccrued.subtract(interestPaid);

                    outstandingPenaltyPerSchedule = (schedule.getPenalty() == null ? BigDecimal.ZERO : schedule.getPenalty())
                            .subtract(schedule.getPenaltyPaid() == null ? BigDecimal.ZERO : schedule.getPenaltyPaid());
                    totalOutstandingPenalty = totalOutstandingPenalty.add(outstandingPenaltyPerSchedule);

                    //Calculate total past due obligations
                    pastDueObligationAmount = pastDueObligationAmount.add(interestOwedPerSchedule)
                            .add(principalOwedPerSchedule).add(outstandingPenaltyPerSchedule);
                }

                totalInterestAccrued = totalInterestAccrued.add(interestAccruedPerSchedule);

                if (LoanRepaymentStatus.LATE.equals(schedule.getPaymentStatus()) ||
                        LoanRepaymentStatus.DUE.equals(schedule.getPaymentStatus())) {

                    interestOwedPerSchedule = schedule.getInterest().subtract(schedule.getInterestPaid() == null ?
                            BigDecimal.ZERO : schedule.getInterestPaid());

                    principalOwedPerSchedule = schedule.getPrincipal().subtract(schedule.getPrincipalPaid() == null ?
                            BigDecimal.ZERO : schedule.getPrincipalPaid());

                    outstandingPenaltyPerSchedule = (schedule.getPenalty() == null ? BigDecimal.ZERO : schedule.getPenalty())
                            .subtract(schedule.getPenaltyPaid() == null ? BigDecimal.ZERO : schedule.getPenaltyPaid());
                    totalOutstandingPenalty = totalOutstandingPenalty.add(outstandingPenaltyPerSchedule);

                    //Calculate total past due obligations
                    pastDueObligationAmount = pastDueObligationAmount.add(interestOwedPerSchedule)
                            .add(principalOwedPerSchedule).add(outstandingPenaltyPerSchedule);
                }

                totalInterestOwed = totalInterestOwed.add(interestOwedPerSchedule);
//                totalPrincipalOwed = totalPrincipalOwed.add(principalOwedPerSchedule);

                    OutstandingBalPaidPerScheduleDto balPaidPerScheduleDto = new OutstandingBalPaidPerScheduleDto();
                    balPaidPerScheduleDto.setScheduleId(schedule.getId());
                    balPaidPerScheduleDto.setPaymentStatus(LoanRepaymentStatus.PAID);
                    balPaidPerScheduleDto.setInterestPaid(roundBigDecimalAmount(interestAccruedPerSchedule));
                    balPaidPerScheduleDto.setPrincipalPaid(roundBigDecimalAmount(principalOwedPerSchedule));
                    balPaidPerScheduleDto.setTotalAmountPaid(roundBigDecimalAmount(principalOwedPerSchedule.add(interestAccruedPerSchedule)));

                    balPaidPerScheduleList.add(balPaidPerScheduleDto);


            } else {
                if (schedule.getDueDate() != null && lastDueDateTime != null && schedule.getDueDate().isAfter(lastDueDateTime)) {
                    lastDueDateTime = schedule.getDueDate();
                }
            }
        }

//        totalPrincipalOwed = totalPrincipalOwed.compareTo(loan.getPrincipal()) > 0 ? loan.getPrincipal() : totalPrincipalOwed;
        BigDecimal totalPrincipalOwed = getPrincipalBalance(loan.getLoanAccount(), token, accountRetrieverClient);

        totalPrincipalOwed =  totalPrincipalOwed.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : totalPrincipalOwed;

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
        loanOutstandingBalanceDto.setRemainingTenorCountInDays(convertRemainingRepaymentFrequencyToTenorInDays(remainingRepaymentPeriods,
                loan.getRepaymentFrequency(), loan.getCustomTenorDuration()));
        loanOutstandingBalanceDto.setLastDueDate(lastDueDateTime == null ? null : lastDueDateTime.toLocalDate());
        return loanOutstandingBalanceDto;
    }


    public LoanRepaymentDto formulateLoanRepaymentsDto(LoanModel loanModel) {

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = calculate(loanModel, getCurrentUserToken());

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
    public Map<String, BigDecimal> sumInterestOrPrincipalRepaymentTaxToJournal(Map<String, BigDecimal> postedTaxChargeResultMap, HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap, final BigDecimal amount, String eventName,
                                                                               final ProductResponseDto productResponseDto,
                                                                               final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                //  for interest repayment
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Taxes)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .forEach((tax) -> {

                            TaxResponseBodyDto taxResponseBodyDto = taxResponsesCacheMap.get(tax.getEventId());

                            if (taxResponseBodyDto == null) {
                                taxResponseBodyDto = taxDetailRetriever.retrieveTaxDetails(tax.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                                taxResponsesCacheMap.put(tax.getEventId(), taxResponseBodyDto);
                            }

                            BigDecimal taxAmt = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                            postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_TAX_AMOUNT, BigDecimal.ZERO).add(taxAmt));
                        });
            }
        }
        return postedTaxChargeResultMap;
    }


    public Map<String, BigDecimal> postInterestOrPrincipalChargesToJournal(Map<String, BigDecimal> postedTaxChargeResultMap, HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap, final ProductResponseDto productResponseDto, BigDecimal amount,
                                                                           String eventName, final String accessToken) {

        if (productResponseDto.getResponseData().getChargeAndTaxResponse() != null) {
            ProductChargeAndTaxResponseBodyDto chargeAndTaxResponseDto = productResponseDto.getResponseData().getChargeAndTaxResponse();
            if (!chargeAndTaxResponseDto.getChargesTaxesPenalties().isEmpty()) {
                chargeAndTaxResponseDto.getChargesTaxesPenalties().stream()
                        .filter((entry) -> entry.getApplicableType().equals(ChargeAndTaxApplicableType.Charges)
                                && entry.getEvent().equalsIgnoreCase(eventName))
                        .forEach((charge) -> {

                            ChargeResponseBodyDto chargeResponseBodyDto = chargeResponseCacheMap.get(charge.getEventId());

                            if (chargeResponseBodyDto == null) {
                                chargeResponseBodyDto = chargeDetailsRetriever.retrieveChargeDetails(charge.getEventId(), CommonUtil.prependBearerToAccessToken(accessToken));
                                chargeResponseCacheMap.put(charge.getEventId(), chargeResponseBodyDto);
                            }


                            BigDecimal totalPayableCharge = loanDisbursementService.calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), amount);

                            postedTaxChargeResultMap.put(POSTED_CHARGE_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_CHARGE_AMOUNT, BigDecimal.ZERO).add(totalPayableCharge));
                        });
            }
        }
        return postedTaxChargeResultMap;
    }

}

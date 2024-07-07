package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.product.RetrieveProductCreditFactoryDetails;
import com.bazaratech.seabaas.client.tax.TaxDetailRetriever;
import com.bazaratech.seabaas.dto.LoanOutstandingBalanceDto;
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
import java.util.*;

import static com.bazaratech.seabaas.util.CommonUtil.roundBigDecimalAmount;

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
    public static final String POSTED_TAX_AMOUNT = "tax";
    public static final String POSTED_CHARGE_AMOUNT = "charge";



    public LoanOutstandingBalanceDto calculate(LoanModel loan) {

        List<LoanRepaymentScheduleModel> loanRepaymentSchedule = loanRepaymentScheduleRepository
                .findByLoanId(loan.getLoanId());

        List<OutstandingBalPaidPerScheduleDto> balPaidPerScheduleList = new ArrayList<>();

        HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap = new HashMap<>();
        HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap = new HashMap<>();

        LoanOutstandingBalanceDto loanOutstandingBalanceDto = new LoanOutstandingBalanceDto();
        BigDecimal totalOutstandingAmountOwed = BigDecimal.ZERO;

        BigDecimal totalInterestOwed =  BigDecimal.ZERO;
        BigDecimal totalInterestAccrued =  BigDecimal.ZERO;
        BigDecimal totalPrincipalOwed =  BigDecimal.ZERO;
        int remainingTenor = 0;

        BigDecimal totalPenalty =  BigDecimal.ZERO;

        for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedule) {

            if (!schedule.getPaymentStatus().equals(LoanRepaymentStatus.PAID)) {

                if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.DUE)) {
                    loanOutstandingBalanceDto.setAScheduledRepaymentDue(true);
                } else if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.LATE)) {
                    loanOutstandingBalanceDto.setAScheduledRepaymentLate(true);
                } else if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.NOT_DUE)) {
                    remainingTenor++;
                }

                BigDecimal interestOwedPerSchedule = BigDecimal.valueOf(schedule.getInterest());
                BigDecimal principalOwedPerSchedule = BigDecimal.valueOf(schedule.getPrincipal());

                BigDecimal interestAccruedPerSchedule = schedule.getInterestAccrued() == null ? BigDecimal.ZERO
                        : BigDecimal.valueOf(schedule.getInterestAccrued());

                BigDecimal penaltyPerSchedule;

                if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                    interestOwedPerSchedule = BigDecimal.valueOf(schedule.getInterest()).subtract(
                            BigDecimal.valueOf(schedule.getInterestPaid() == null ? 0.00 : schedule.getInterestPaid()));
                    principalOwedPerSchedule = BigDecimal.valueOf(schedule.getPrincipal()).subtract(
                            BigDecimal.valueOf(schedule.getPrincipalPaid() == null ? 0.00 : schedule.getPrincipalPaid()));
                    BigDecimal interestAccrued = schedule.getInterestAccrued() == null ? BigDecimal.ZERO : BigDecimal.valueOf(schedule.getInterestAccrued());
                    BigDecimal interestPaid = schedule.getInterestPaid() == null ? BigDecimal.ZERO : BigDecimal.valueOf(schedule.getInterestPaid());
                    interestAccruedPerSchedule = interestAccrued.subtract(interestPaid);
                }

                totalInterestAccrued = totalInterestAccrued.add(interestAccruedPerSchedule);

                if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {
                    penaltyPerSchedule = (schedule.getPenalty() == null ? BigDecimal.ZERO : BigDecimal.valueOf(schedule.getPenalty()))
                            .subtract(schedule.getPenaltyPaid() == null ? BigDecimal.ZERO : BigDecimal.valueOf(schedule.getPenaltyPaid()));
                    totalPenalty = totalPenalty.add(penaltyPerSchedule);
                }

                totalInterestOwed = totalInterestOwed.add(interestOwedPerSchedule);
                totalPrincipalOwed = totalPrincipalOwed.add(principalOwedPerSchedule);

                    OutstandingBalPaidPerScheduleDto balPaidPerScheduleDto = new OutstandingBalPaidPerScheduleDto();
                    balPaidPerScheduleDto.setScheduleId(schedule.getId());
                    balPaidPerScheduleDto.setPaymentStatus(LoanRepaymentStatus.PAID);
                    balPaidPerScheduleDto.setInterestPaid(roundBigDecimalAmount(interestAccruedPerSchedule));
                    balPaidPerScheduleDto.setPrincipalPaid(roundBigDecimalAmount(principalOwedPerSchedule));
                    balPaidPerScheduleDto.setTotalAmountPaid(roundBigDecimalAmount(principalOwedPerSchedule.add(interestAccruedPerSchedule)));

                    balPaidPerScheduleList.add(balPaidPerScheduleDto);


            }
        }

        totalPrincipalOwed = totalPrincipalOwed.compareTo(loan.getPrincipal()) > 0 ? loan.getPrincipal() : totalPrincipalOwed;

        totalOutstandingAmountOwed = totalInterestAccrued.add(totalPrincipalOwed).add(totalPenalty);


        loanOutstandingBalanceDto.setTotalOutstandingAmountOwed(roundBigDecimalAmount(totalOutstandingAmountOwed));
        loanOutstandingBalanceDto.setTotalPenalty(roundBigDecimalAmount(totalPenalty));
        loanOutstandingBalanceDto.setTotalInterestAccrued(roundBigDecimalAmount(totalInterestAccrued));
        loanOutstandingBalanceDto.setTotalPrincipalOwed(roundBigDecimalAmount(totalPrincipalOwed));
        loanOutstandingBalanceDto.setChargeResponseCacheMap(chargeResponseCacheMap);
        loanOutstandingBalanceDto.setTaxResponsesCacheMap(taxResponsesCacheMap);
        loanOutstandingBalanceDto.setLoanRepaymentSchedule(loanRepaymentSchedule);
        loanOutstandingBalanceDto.setTotalInterestOwed(roundBigDecimalAmount(totalInterestOwed));
        loanOutstandingBalanceDto.setBalPaidPerScheduleDtoList(balPaidPerScheduleList);
        loanOutstandingBalanceDto.setRemainingTenorCount(remainingTenor);
        return loanOutstandingBalanceDto;
    }


    public Map<String, Double> sumInterestOrPrincipalRepaymentTaxToJournal(Map<String, Double> postedTaxChargeResultMap, HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap, final Double amount, String eventName,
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

                            Double taxAmt = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), BigDecimal.valueOf(amount));
                            postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_TAX_AMOUNT, 0.00) + taxAmt.doubleValue());
                        });
            }
        }
        return postedTaxChargeResultMap;
    }


    public Map<String, Double> postInterestOrPrincipalChargesToJournal(Map<String, Double> postedTaxChargeResultMap, HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap, final ProductResponseDto productResponseDto, Double amount,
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


                            Double totalPayableCharge = loanDisbursementService.calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), BigDecimal.valueOf(amount));

                            postedTaxChargeResultMap.put(POSTED_CHARGE_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_CHARGE_AMOUNT, 0.00) + totalPayableCharge);
                        });
            }
        }
        return postedTaxChargeResultMap;
    }

}

package com.bazaratech.seabaas.services;

import com.bazaratech.seabaas.client.charge.ChargeDetailRetriever;
import com.bazaratech.seabaas.client.product.RetrieveProductDetails;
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

import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class LoanOutstandingBalanceCalculator {
    private final RetrieveProductDetails productDetails;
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
        double totalOutstandingAmountOwed;

        double totalInterestOwed = 0.00;
        double totalInterestAccrued = 0.00;
        double totalPrincipalOwed = 0.00;
        int remainingTenor = 0;

        double totalPenalty = 0.00;

        for (LoanRepaymentScheduleModel schedule : loanRepaymentSchedule) {

            if (!schedule.getPaymentStatus().equals(LoanRepaymentStatus.PAID)) {

                if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.DUE)) {
                    loanOutstandingBalanceDto.setAScheduledRepaymentDue(true);
                } else if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.LATE)) {
                    loanOutstandingBalanceDto.setAScheduledRepaymentLate(true);
                } else if (schedule.getPaymentStatus().equals(LoanRepaymentStatus.NOT_DUE)) {
                    remainingTenor++;
                }

                double totalInterestOwedPerSchedule = schedule.getInterest();
                double totalPrincipalOwedPerSchedule = schedule.getPrincipal();

                double totalInterestAccruedPerSchedule = schedule.getInterestAccrued() == null ? 0.00 : schedule.getInterestAccrued();
                double totalPenaltyPerSchedule;

                if (LoanRepaymentStatus.PARTIALLY_PAID == schedule.getPaymentStatus()) {
                    totalInterestOwedPerSchedule = schedule.getInterest() - schedule.getInterestPaid();
                    totalPrincipalOwedPerSchedule = schedule.getPrincipal() - schedule.getPrincipalPaid();
                    Double interestAccrued = schedule.getInterestAccrued() == null ? 0.00 : schedule.getInterestAccrued();
                    Double interestPaid = schedule.getInterestPaid() == null ? 0.00 : schedule.getInterestPaid();
                    totalInterestAccruedPerSchedule = interestAccrued - interestPaid;
                }

                totalInterestAccrued += totalInterestAccruedPerSchedule;

                if (schedule.getPaymentStatus() == LoanRepaymentStatus.LATE) {
                    totalPenaltyPerSchedule = (schedule.getPenalty() == null ? 0.00 : schedule.getPenalty())
                            - (schedule.getPenaltyPaid() == null ? 0.00 : schedule.getPenaltyPaid());
                    totalPenalty += totalPenaltyPerSchedule;
                }

                totalInterestOwed += totalInterestOwedPerSchedule;
                totalPrincipalOwed += totalPrincipalOwedPerSchedule;

                    //This needs to be reviewed
                    OutstandingBalPaidPerScheduleDto balPaidPerScheduleDto = new OutstandingBalPaidPerScheduleDto();
                    balPaidPerScheduleDto.setScheduleId(schedule.getId());
                    balPaidPerScheduleDto.setPaymentStatus(LoanRepaymentStatus.PAID);
                    balPaidPerScheduleDto.setInterestPaid(totalInterestAccruedPerSchedule);
                    balPaidPerScheduleDto.setPrincipalPaid(totalPrincipalOwedPerSchedule);
                    balPaidPerScheduleDto.setTotalAmountPaid(totalPrincipalOwedPerSchedule + totalInterestAccruedPerSchedule);

                    balPaidPerScheduleList.add(balPaidPerScheduleDto);


            }
        }
        totalOutstandingAmountOwed = totalInterestAccrued + totalPrincipalOwed +  totalPenalty;


        loanOutstandingBalanceDto.setTotalOutstandingAmountOwed(totalOutstandingAmountOwed);
        loanOutstandingBalanceDto.setTotalPenalty(totalPenalty);
        loanOutstandingBalanceDto.setTotalInterestAccrued(totalInterestAccrued);
        loanOutstandingBalanceDto.setTotalPrincipalOwed(totalPrincipalOwed);
        loanOutstandingBalanceDto.setChargeResponseCacheMap(chargeResponseCacheMap);
        loanOutstandingBalanceDto.setTaxResponsesCacheMap(taxResponsesCacheMap);
        loanOutstandingBalanceDto.setLoanRepaymentSchedule(loanRepaymentSchedule);
        loanOutstandingBalanceDto.setTotalInterestOwed(totalInterestOwed);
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

                            double taxAmt = loanDisbursementService.calculateTotalPayableTaxChargeOnLoan(taxResponseBodyDto.getData().getTax_values(), amount);
                            postedTaxChargeResultMap.put(POSTED_TAX_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_TAX_AMOUNT, 0.00) + taxAmt);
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


                            Double totalPayableCharge = loanDisbursementService.calculateTotalPayableChargesOnLoan(chargeResponseBodyDto.getData().getCharge_value(), amount);

                            postedTaxChargeResultMap.put(POSTED_CHARGE_AMOUNT, postedTaxChargeResultMap.getOrDefault(POSTED_CHARGE_AMOUNT, 0.00) + totalPayableCharge);
                        });
            }
        }
        return postedTaxChargeResultMap;
    }

}

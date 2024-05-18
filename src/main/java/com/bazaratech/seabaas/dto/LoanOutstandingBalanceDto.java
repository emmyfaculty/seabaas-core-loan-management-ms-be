package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import lombok.Getter;
import lombok.Setter;

import java.util.HashMap;
import java.util.List;

@Getter
@Setter
public class LoanOutstandingBalanceDto {
    private Double totalOutstandingAmountOwed;
    private Double totalInterestAccrued;
    private Double totalPrincipalOwed;
    private Double totalFeesAndTaxesOwed;
    private Double totalInterestOwed;
    private Double totalPenalty;
    private HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap;
    private HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap;
    private List<LoanRepaymentScheduleModel> loanRepaymentSchedule;
    private List<OutstandingBalPaidPerScheduleDto> balPaidPerScheduleDtoList;
    private ProductResponseDto productResponseDto;
}

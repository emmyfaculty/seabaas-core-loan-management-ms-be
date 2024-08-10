package com.bazaratech.seabaas.dto;

import com.bazaratech.seabaas.dto.response.ChargeResponseBodyDto;
import com.bazaratech.seabaas.dto.response.TaxResponseBodyDto;
import com.bazaratech.seabaas.model.LoanRepaymentScheduleModel;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;

@Getter
@Setter
public class LoanOutstandingBalanceDto {
    private BigDecimal totalOutstandingAmountOwed;
    private BigDecimal totalInterestAccrued;
    private BigDecimal totalPrincipalOwed;
    private BigDecimal totalFeesAndTaxesOwed;
    private BigDecimal totalInterestOwed;
    private BigDecimal totalFullTermInterest;
    private BigDecimal totalOutstandingPenalty;
    private BigDecimal totalPrincipalPaid;
    private BigDecimal totalInterestPaid;
    private BigDecimal totalPenaltyCharged;
    private BigDecimal totalPenaltyPaid;
    private LocalDate moratoriumExpiryDate;
    private boolean isMoratoriumPeriodActive;
    private LocalDateTime nextRepaymentDate;
    private BigDecimal pastDueObligationAmount;
    private int remainingRepaymentPeriods;
    private int remainingTenorCountInDays;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private LocalDate lastDueDate;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private boolean aScheduledRepaymentDue;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private boolean aScheduledRepaymentLate;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private HashMap<String, TaxResponseBodyDto> taxResponsesCacheMap;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private HashMap<String, ChargeResponseBodyDto> chargeResponseCacheMap;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private List<LoanRepaymentScheduleModel> loanRepaymentSchedule;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private List<OutstandingBalPaidPerScheduleDto> balPaidPerScheduleDtoList;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(hidden = true)
    private ProductResponseDto productResponseDto;
}

package com.bazaratech.seabaas.dto.request;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class InterestRateHistoryRequestDto {
    private UUID loanId;

    private BigDecimal oldRate;

    private BigDecimal newRate;

    private String initiatedBy;

    private LocalDateTime createdTime;

}

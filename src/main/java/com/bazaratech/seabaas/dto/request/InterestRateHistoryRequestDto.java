package com.bazaratech.seabaas.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Setter
@Getter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class InterestRateHistoryRequestDto {
    private UUID loanId;

    private BigDecimal oldRate;

    private BigDecimal newRate;

    private String initiatedBy;

    private LocalDateTime createdTime;

}

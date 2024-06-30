package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.LoanRequestType;
import com.bazaratech.seabaas.enums.WaiverRequestStatus;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@ToString
public class WaiverRequestResponseDto {
    private UUID loanId;
    private UUID requestId;
    private BigDecimal newPrincipal;
    private Integer newTenor;
    private BigDecimal newInterestRate;
    private String reason;
    private WaiverRequestStatus status;
    private LocalDateTime createdAt;
    private String createdBy;
    private UUID createdById;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private UUID updatedById;
    private LoanRequestType requestType;
}

package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.*;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class RestructuringLoanResponseDto {
    private UUID loanId;
    private BigDecimal totalOutstandingBalance;
    private String loanAccount;
    private LoanActivityState loanStatus;
    private String productName;
    private Timestamp updatedOn;
    private String reviewedBy;
    private UUID loanTypeId;
    private String loanTypeName;
    private Boolean isRecord;
    private Boolean isRequest;
    private Boolean isDraft;
    private RequestStatusEnum recordStatus;
    private String createdBy;
    private LoanResponseDto loan;

}

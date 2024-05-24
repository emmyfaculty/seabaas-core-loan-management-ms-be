package com.bazaratech.seabaas.dto.response;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.RestructuringStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.UUID;

@Getter
@Setter
@ToString
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanRestructureHistoryResponseDto {

    private String customerName;

    private String customerId;

    private String acctNo;

    private String bvn;

    private UUID loanId;

    private BigDecimal oldPrincipal;

    private BigDecimal newPrincipal;

    private BigDecimal totalOutstandingBalance;

    private Integer oldInterestRate;

    private Integer newInterestRate;

    private Integer oldTenorValue;

    private Integer newTenorValue;

    private LoanTenorPeriod oldTenorPeriod;

    private LoanTenorPeriod newTenorPeriod;

    private RestructuringStatus status;

    private String createdBy;

    private UUID createdById;

    private Timestamp dateCreated;

    private UUID lastModifiedById;

    private String lastModifiedBy;

    private Timestamp lastModifiedDate;

    private String reviewedBy;

    private UUID reviewedById;

    private Timestamp reviewedDate;

    private Timestamp deletedDate;

    private String initiatorBranch;

    private String reviewerBranch;

    private String reviewer;
    private String reviewerComment;
}

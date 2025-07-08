package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.math.BigDecimal;

import org.springframework.cglib.core.Local;

import com.bazaratech.seabaas.enums.LoanRepaymentStatus;

@Getter
@Setter
public class LoanRepaymentScheduleDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID id;
    private String scheduleData;
    private LocalDateTime deletedDate;
    private UUID deletedById;
    private String deleteBy;
    private UUID createdById;
    private String createdBy;
    private LocalDateTime dateCreated;
    private UUID lastModifiedById;
    private String lastModifiedBy;
    private LocalDateTime lastModifiedDate;
    private String tenantId;
    private UUID loanId;
    private BigDecimal totalAmount;
    private BigDecimal principal;
    private BigDecimal interest;
    private BigDecimal accuredInterest;
    private LoanRepaymentStatus paymentStatus;
    private LocalDate dueDate;
    private LocalDate scheduleStartDate;
    private String currency;
    private BigDecimal outstandingPrincialBalance;
    private BigDecimal outstandingInterestBalance;
    private BigDecimal outstandingFeesBalance;
    private BigDecimal outstandingPenaltyBalance;
    private BigDecimal totalOutstandingBalance;
    private BigDecimal openingPrincialBalance;
    private LocalDate gracePeriod;
    private LocalDate dateFullyPaid;
    private int periodsInDay;
    private BigDecimal deferredInterest;

}


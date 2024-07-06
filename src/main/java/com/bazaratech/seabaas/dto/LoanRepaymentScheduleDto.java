package com.bazaratech.seabaas.dto;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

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
    private double totalAmount;
    private double principal;
    private double interest;
    private double accuredInterest;
    private LoanRepaymentStatus paymentStatus;
    private LocalDateTime dueDate;
    private String currency;
    private double outstandingPrincialBalance;
    private double openingPrincialBalance;
    private LocalDateTime gracePeriod;



}


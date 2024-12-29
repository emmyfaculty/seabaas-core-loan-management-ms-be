package com.bazaratech.seabaas.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import com.bazaratech.seabaas.enums.LoanTenorPeriod;
import com.bazaratech.seabaas.enums.OverdraftContractStatus;
import com.bazaratech.seabaas.enums.OverdraftRolloverSpecificationEnum;

import jakarta.persistence.Column;

import jakarta.persistence.Column;

    @Setter
    @Getter
    public class InnerOverDraftResponseDto {
        private UUID contractId;
        private String overdraftProduct;
        private UUID productId;
        private OverdraftContractStatus status;
        private String accountNumber;
        private BigDecimal overdraftLimit;
        private BigDecimal amountOverdrawn;
        private BigDecimal interest;
        private BigDecimal totalRepayment;
        private BigDecimal amountPaid;
        private BigDecimal outstandingBalance;
        private BigDecimal principalBalance;
        private BigDecimal interestBalance;
        private Long daysLate;
        private BigDecimal penaltyDue;
        private String currency;
        private LocalDate tenorDueDate;
        private LoanTenorPeriod tenorPeriod;
        private Integer tenorValue;
        private OverdraftRolloverSpecificationEnum overdraftRolloverSpecification;

        private String accountName;
        private BigDecimal interestRate;
        private LocalDate expiryDate;
        private UUID initiatedById;
        private String initiatedByName;
        private UUID approvedById;
        private String approvedByName;
        private Timestamp dateCreated;
        private Timestamp dateUpdated;
    }

package co.peerless.seabaas.dto;

import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanStatus;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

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
    private BigDecimal interestPaid;
    private BigDecimal accuredInterest;
    private LoanRepaymentStatus paymentStatus;
    private LocalDate dueDate;
    private BigDecimal penaltyPaid;
    private LocalDate scheduleStartDate;
    private String currency;
    private BigDecimal outstandingPrincialBalance;
    private BigDecimal outstandingInterestBalance;
    private BigDecimal outstandingFeesBalance;
    private BigDecimal outstandingPenaltyBalance;
    private BigDecimal totalOutstandingBalance;
    private BigDecimal openingPrincialBalance;
    private BigDecimal closingPrincipalBalance;
    private LoanRepaymentStatus loanStatus;
    private LocalDate gracePeriod;
    private LocalDate dateFullyPaid;
    private int periodsInDay;
    private BigDecimal deferredInterest;

}


package co.peerless.seabaas.dto.response;

import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.OverdraftContractStatus;
import co.peerless.seabaas.enums.OverdraftRolloverSpecificationEnum;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.UUID;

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

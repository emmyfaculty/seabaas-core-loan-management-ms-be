package co.peerless.seabaas.dto;

import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.enums.LoanStatus;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Setter
@Getter
@Data
public class DueLoanRepaymentDto {
    private UUID loanId;
    private LoanStatus status;
    private LoanRepaymentStatus repaymentStatus;
    private UUID id;
    private LocalDate gracePeriod;
    private String customerName;
    private LocalDate dueDate;
    private BigDecimal principal;
    private BigDecimal interest;
    private BigDecimal fees;
    private BigDecimal totalAmount;
    private String emails;
    private String relationshipOfficerId;
    private String relationshipOfficerEmail;
    private String relationshipOfficerName;
    private String currency;
}



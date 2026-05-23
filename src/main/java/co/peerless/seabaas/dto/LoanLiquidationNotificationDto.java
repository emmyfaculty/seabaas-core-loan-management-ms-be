package co.peerless.seabaas.dto;

import co.peerless.seabaas.enums.LiquidationEvent;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class LoanLiquidationNotificationDto {

    private UUID loanId;
    private String facilityAccountNumber;
    private String customerName;
    private String customerEmails;
    private String relationshipOfficerEmail;
    private String relationshipOfficerName;
    private String facilityType;
    private BigDecimal liquidationAmount;
    private BigDecimal outstandingBalance;
    private LocalDate liquidationDate;
    private LiquidationEvent liquidationType;
    private List<LoanRepaymentScheduleDto> repaymentSchedule;

}

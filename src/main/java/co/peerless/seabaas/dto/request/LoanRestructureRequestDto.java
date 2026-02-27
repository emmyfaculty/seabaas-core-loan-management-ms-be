package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.exceptions.BadRequestException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanRestructureRequestDto implements Serializable {
    @NotNull(message = "loan Id cannot be null")
    private UUID loanId;
    @NotNull(message = "outstanding balance cannot be null")
    @DecimalMin(value = "1.00", message = "outstanding balance be at least 1.00")
    private BigDecimal outstandingBalance;
    @NotNull(message = "new Principal cannot be null")
    @DecimalMin(value = "1.00", message = "new principal be at least 1.00")
    private BigDecimal newPrincipal;
    @NotNull(message = "interest rate cannot be null")
    private BigDecimal interestRate;
    @NotNull(message = "tenor value cannot be null")
    private Integer tenorValue;
    @NotNull(message = "tenor period cannot be null")
    private LoanTenorPeriod tenorPeriod;
    @NotNull(message = "repayment frequency cannot be null")
    private LoanRepaymentFrequency repaymentFrequency;
    @NotNull(message = "repayment pattern cannot be null")
    private LoanRepaymentPattern repaymentPattern;
    private BulletType bulletType;
    private LocalDate repaymentStartDate;
    private Timestamp customStartDate;
    private String customTenor;
    private LoanCustomTenorPeriod customTenorDuration;
    private Boolean isSlab;
    private List<CustomRepaymentDateRange> repaymentDateRange;
    private Boolean generateAccount;

    @Valid
    private List<ChargeRequestDto> charges;


    public void validateRepaymentStartDate() {
        if (isSlab != null && isSlab && repaymentStartDate != null && !repaymentStartDate.isAfter(LocalDate.now().minusDays(1))) {
            throw new BadRequestException("Repayment start date cannot be before today");
        }
    }

    public void validateBulletType() {
        if (LoanRepaymentPattern.BULLET.equals(repaymentPattern)) {
            if (bulletType == null) {
                throw new BadRequestException("bulletType cannot be null when a BULLET loan-repayment pattern is selected.");
            }
        }
    }

}

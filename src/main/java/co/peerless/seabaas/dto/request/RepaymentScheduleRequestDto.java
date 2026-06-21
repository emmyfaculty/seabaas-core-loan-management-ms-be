package co.peerless.seabaas.dto.request;

import co.peerless.seabaas.enums.BulletType;
import co.peerless.seabaas.enums.LoanCustomTenorPeriod;
import co.peerless.seabaas.enums.LoanRepaymentFrequency;
import co.peerless.seabaas.enums.LoanRepaymentPattern;
import co.peerless.seabaas.enums.LoanTenorPeriod;
import co.peerless.seabaas.enums.MoratoriumDuration;
import co.peerless.seabaas.enums.RepaymentStartDateBehavior;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@ToString
public class RepaymentScheduleRequestDto {

    @NotNull(message = "InterestRate cannot be null")
    private BigDecimal interestRate;
    private Boolean isTranchRequest = false;
    @NotNull(message = "Tenor value cannot be null")
    @Min(value = 1, message = "tenorValue cannot be less than 1")
    private Integer tenorValue;
    @NotNull(message = "Tenor period cannot be null")
    private LoanTenorPeriod tenorPeriod;
    @NotNull(message = "isMoratoriumReq cannot be null")
    private Boolean isMoratoriumReq;
    @NotNull(message = "moratorium value cannot be null")
    private Integer moratoriumValue;
    @NotNull(message = "moratorium period cannot be null")
    private String moratoriumPeriod;
    @NotNull(message = "Moratorium duration cannot be null")
    private MoratoriumDuration moratoriumDuration;
    @NotNull(message = "Repayment frequency cannot be null")
    private LoanRepaymentFrequency repaymentFrequency;
    @NotNull(message = "principal cannot be null")
    private BigDecimal principal;
    @NotNull(message = "equity contribution cannot be null")
    private BigInteger equityContribution;
    @NotNull(message = "repayment pattern cannot be null")
    private LoanRepaymentPattern repaymentPattern;
    @NotNull(message = "Grace period cannot be null")
    private LoanTenorPeriod gracePeriod;
    @NotNull(message = "isGraceReq cannot be null")
    private Boolean isGraceReq;
    private BulletType bulletType = BulletType.INTEREST_REPAYMENT;
    private RepaymentStartDateBehavior repaymentStartDateBehavior;
    private Integer graceValue;
    private UUID loanId;
    @NotNull(message = "product id cannot be null")
    private UUID productId;
    private LocalDate repaymentStartDate;
    private Timestamp customStartDate;
    private Integer customTenor;
    private LoanCustomTenorPeriod customTenorDuration;
    private boolean isTemporary;

}

package co.peerless.seabaas.model.lms;

import co.peerless.seabaas.enums.LoanRepaymentStatus;
import co.peerless.seabaas.util.converters.LoanRepaymentStatusConverter;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lm_over_payment_schedule")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OverPaymentScheduleModel {
    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "lm_id", columnDefinition = "BINARY(16)")
    private UUID id;

    @Column(name = "lm_schedule_id", nullable = false)
    private UUID scheduleId;

    @Column(name = "lm_loan_id", nullable = false)
    private UUID loanId;

    @Column(name = "lm_total_amount", nullable = false)
    private BigDecimal totalAmount;

    @Column(name = "lm_total_amount_paid", nullable = false)
    private BigDecimal totalAmountPaid;

    @Convert(converter = LoanRepaymentStatusConverter.class)
    @Basic(optional = false)
    @Enumerated(EnumType.STRING)
    @Column(name = "lm_payment_status")
    private LoanRepaymentStatus paymentStatus;


    @Column(name = "lm_created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
